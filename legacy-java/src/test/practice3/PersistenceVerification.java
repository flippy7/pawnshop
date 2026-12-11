package pawnshop;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.io.*;

/** Явні перевірки реальних файлів і процесів без залежності від прапорця -ea. */
public class PersistenceVerification {
    static int checks;
    static Path root;
    interface Action { void run() throws Exception; }
    static void check(boolean ok, String label) {
        if (!ok) throw new IllegalStateException("Перевірка не пройдена: " + label);
        System.out.println("PASS " + (++checks) + ": " + label);
    }
    static Throwable fails(Action action) {
        try { action.run(); } catch (Exception e) { return e; }
        throw new IllegalStateException("Очікуваної помилки немає");
    }
    static CollateralItem item(String id, String text, String value) {
        CollateralItem i = new CollateralItem(id, text); i.setAppraisedValue(new BigDecimal(value)); return i;
    }
    static SqliteCollateralItemStorage storage(Connection c) {
        var s = new SqliteCollateralItemStorage(c); s.initialize(); return s;
    }
    static void save(ICollateralItemStorage s, CollateralItem... items) {
        s.saveCollateralItems(() -> { for (var i : items) s.saveCollateralItem(i); });
    }
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("inspect")) {
            try (Connection c = VerificationStorageService.open(Path.of("target/pawnshop.db"))) {
                System.out.println("SQLITE ROWS " + VerificationStorageService.snapshot(c));
            }
            return;
        }
        if (args.length == 1 && args[0].equals("empty-report")) {
            try (Connection c = VerificationStorageService.open(Path.of("target/empty.db"))) {
                new CollateralHtmlReport().writeReport(storage(c).findAllCollateralItems(), Path.of("target/empty.html"));
            }
            return;
        }
        if (args.length == 1) { pipelineFault(args[0]); return; }
        root = Files.createTempDirectory("pawnshop-check-");
        try {
            persistence(); transactions(); schemas(); processes(); injection(); reports(); pipelineFailures();
            System.out.println("Усі перевірки збереження успішні: " + checks);
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }
    static void persistence() throws Exception {
        Path db = root.resolve("roundtrip.db");
        var original = item("I1", "  Український & <опис> \" '  ", "9223372036854775808.01");
        try (Connection c = VerificationStorageService.open(db)) {
            var s = storage(c); s.initialize(); save(s, original, item("i1", "Інший", "840.01"), item("foreign", "Сторонній", "1"));
            check(fails(() -> s.saveCollateralItem(original)) instanceof IllegalStateException, "Запис поза кроком заборонений");
            check(fails(() -> item("bad", "Опис", "840.005")) instanceof IllegalArgumentException, "Частки копійки відхилено");
        }
        try (Connection c = VerificationStorageService.open(db)) {
            var s = storage(c); var all = s.findAllCollateralItems();
            var restored = all.stream().filter(i -> i.getId().equals("I1")).findFirst().orElseThrow();
            check(all.size() == 3 && restored != original && restored.getDescription().equals(original.getDescription())
                    && restored.getAppraisedValue().equals(original.getAppraisedValue()), "Нове Connection: точні атрибути, великі суми, I1/i1");
            restored.setAppraisedValue(new BigDecimal("2"));
            check(s.findAllCollateralItems().stream().anyMatch(i -> i.getAppraisedValue().equals(original.getAppraisedValue())), "Відновлені об'єкти незалежні");
            save(s, item("I1", "Оновлено", "840.000"));
            check(s.findAllCollateralItems().size() == 3 && VerificationStorageService.snapshot(c).contains("I1|Оновлено|840.00"), "UPSERT без дублікатів, сторонні рядки збережені");
            VerificationStorageService.corruptValue(c);
            check(fails(s::findAllCollateralItems) instanceof IllegalStateException, "Пошкоджений рядок відхиляє повне читання");
        }
    }
    static void transactions() throws Exception {
        Path db = root.resolve("transactions.db");
        try (Connection c = VerificationStorageService.open(db)) {
            var s = storage(c); save(s, item("old", "Старий", "10")); var before = VerificationStorageService.snapshot(c);
            VerificationStorageService.failThird(c);
            fails(() -> save(s, item("old", "Змінений", "20"), item("new", "Новий", "30"), item("fail", "Збій", "40")));
            check(before.equals(VerificationStorageService.snapshot(c)), "Реальний збій третього запису: повний rollback оновлення й вставлення");
            fails(() -> s.saveCollateralItems(() -> s.saveCollateralItems(() -> {})));
            check(before.equals(VerificationStorageService.snapshot(c)), "Вкладені кроки заборонені");
            VerificationStorageService.removeThirdFailure(c);
            save(s, item("new", "Ручний повтор", "30"));
            check(s.findAllCollateralItems().size() == 2, "Ручний повтор після rollback без clean");
        }
        for (String mode : List.of("before", "after", "rollback")) {
            try (Connection real = VerificationStorageService.open(db)) {
                var f = new VerificationStorageService.Faults(real); var s = storage(f.connection());
                var snapshot = VerificationStorageService.snapshot(real);
                f.commitBefore = mode.equals("before"); f.commitAfter = mode.equals("after"); f.rollback = mode.equals("rollback"); f.close = true;
                Throwable e = fails(() -> s.saveCollateralItems(() -> {
                    s.saveCollateralItem(item("uncertain", mode, "50"));
                    if (f.rollback) throw new IllegalStateException("Первинний збій callback");
                }));
                check(f.autoTrue == 0 && f.closes == 1 && f.rollbacks == 1 && real.isClosed(), "Невизначений результат " + mode + ": закриття без auto-commit");
                check(e.getMessage().contains("перевір") && e.getMessage().contains("непідтвердж") && e.getCause() != null, "Діагностика окремої перевірки БД: " + mode);
                check(e.getCause().getSuppressed().length >= 1, "Збережено suppressed-помилки очищення: " + mode);
                try (Connection reopened = VerificationStorageService.open(db)) {
                    var rows = VerificationStorageService.snapshot(reopened);
                    check(mode.equals("after") ? rows.contains("uncertain|after|50.00") : rows.equals(snapshot), "Окрема перевірка фактичного стану: " + mode);
                    save(storage(reopened), item("repeated", "Повтор після окремої перевірки", "1"));
                }
            }
        }
        try (Connection real = VerificationStorageService.open(db)) {
            var f = new VerificationStorageService.Faults(real); var s = storage(f.connection());
            save(s, item("committed", "Підтверджений", "99")); f.read = true; fails(s::findAllCollateralItems);
            check(f.commits == 1 && f.rollbacks == 0 && VerificationStorageService.snapshot(real).contains("committed|Підтверджений|99.00"), "Збій читання не скасовує commit");
            f.read = false; check(!s.findAllCollateralItems().isEmpty(), "Ручний повтор читання без clean");
        }
        try (Connection lock = VerificationStorageService.open(db); Connection other = VerificationStorageService.open(db)) {
            var s = storage(other); lock.setAutoCommit(false);
            VerificationStorageService.lockRows(lock);
            fails(() -> save(s, item("locked", "Блокування", "1"))); lock.rollback();
            save(s, item("locked", "Повтор", "1")); check(true, "Блокування SQLite та повтор після звільнення");
        }
        check(fails(() -> VerificationStorageService.open(root)) instanceof SQLException, "Недоступна БД: шлях є каталогом");
    }
    static void schemas() throws Exception {
        for (int fixture = 0; fixture < VerificationStorageService.incompatibleSchemaCount(); fixture++) {
            int index = fixture + 1;
            Path dir = Files.createDirectory(root.resolve("schema-" + index)); Files.createDirectory(dir.resolve("target"));
            Path db = dir.resolve("target/pawnshop.db"); Path html = dir.resolve("target/collateral-items.html"); Files.writeString(html, "Старий звіт");
            String schema;
            try (Connection c = VerificationStorageService.open(db)) {
                VerificationStorageService.prepareIncompatible(c, fixture);
                schema = VerificationStorageService.schema(c); fails(() -> storage(c));
            }
            byte[] originalFile = Files.readAllBytes(db);
            var r = process(dir, "all");
            check(r.code == 1 && !r.output.contains("Маршрут") && Files.readString(html).equals("Старий звіт"), "Несумісна схема: initialize до сценаріїв, код 1, старий HTML: " + index);
            try (Connection c = VerificationStorageService.open(db)) { check(schema.equals(VerificationStorageService.schema(c)), "Схему не перебудовано: " + index); }
            check(Arrays.equals(originalFile, Files.readAllBytes(db)), "Несумісна БД побайтово збережена разом із записами: " + index);
        }
        Path dir = Files.createDirectory(root.resolve("corrupt")); Files.createDirectory(dir.resolve("target"));
        Path db = dir.resolve("target/pawnshop.db"); byte[] bytes = "Це не SQLite".getBytes(StandardCharsets.UTF_8); Files.write(db, bytes);
        Files.writeString(dir.resolve("target/collateral-items.html"), "Старий");
        var r = process(dir, "all"); check(r.code == 1 && !r.output.contains("Маршрут") && Arrays.equals(bytes, Files.readAllBytes(db))
                && Files.readString(dir.resolve("target/collateral-items.html")).equals("Старий"), "Пошкоджений файл і старий HTML не замінено");
        try (Connection c = VerificationStorageService.open(root.resolve("compatible.db"))) {
            VerificationStorageService.createForeignTable(c);
            var s = storage(c); save(s, item("x", "Сумісний", "1"));
            VerificationStorageService.reorderTable(c);
            s.initialize(); save(s, item("x", "Сумісний", "1")); s.initialize();
            check(s.findAllCollateralItems().size() == 1 && VerificationStorageService.schema(c).contains("foreign_table"), "Інший порядок колонок, стороння таблиця, відсутня таблиця");
        }
    }
    record Result(int code, String output) {}
    static Result process(Path dir, String... args) throws Exception {
        return processClass(dir, "pawnshop.Main", args);
    }
    static Result processClass(Path dir, String type, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), type));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8); int code = p.waitFor();
        System.out.println("PROCESS " + command + "\nDIRECTORY " + dir + "\n" + output + "JAVA EXIT CODE " + code);
        return new Result(code, output);
    }
    static void processes() throws Exception {
        Path dir = Files.createDirectory(root.resolve("cli"));
        for (String[] args : List.of(new String[]{"fault-check"}, new String[]{"unknown"}, new String[]{"all", "extra"})) {
            var r = process(dir, args); check(r.code == (args[0].equals("fault-check") ? 1 : 2) && !Files.exists(dir.resolve("target")), "Аварійні/некоректні режими без доступу до БД");
        }
        var r = process(dir); check(r.code == 0 && r.output.contains("4 маршрути"), "Main без аргументів: чотири маршрути, код 0");
        String baseline = Files.readString(Path.of("specs/002-pawnshop-prototype/logs/t055-all.stdout.log"), StandardCharsets.UTF_8).replace("\r\n", "\n").replace("Active code page: 65001\n", "").replace("\ufeff", "").strip();
        check(r.output.replace("\r\n", "\n").contains(baseline), "100% старих повідомлень all збережено в тому самому порядку");
        try (Connection c = VerificationStorageService.open(dir.resolve("target/pawnshop.db"))) {
            check(VerificationStorageService.snapshot(c).equals(List.of("I1|Годинник|1000.00", "I3|Годинник|1000.00", "I5|Годинник|1000.00", "I7|Годинник|1000.00")), "Усі й лише чотири договори all включно з Rejected");
            save(storage(c), item("foreign", "Сторонній", "0.01"));
        }
        r = process(dir, "all"); check(r.code == 0, "Повтор all без clean");
        try (Connection c = VerificationStorageService.open(dir.resolve("target/pawnshop.db"))) { check(storage(c).findAllCollateralItems().size() == 5, "Повтор зі стороннім рядком без дублікатів"); }
        r = process(dir, "verify"); check(r.code == 0 && r.output.contains("Усі перевірки успішні"), "Старий verify проходить");
        baseline = Files.readString(Path.of("specs/002-pawnshop-prototype/logs/t055-verify.stdout.log"), StandardCharsets.UTF_8).replace("\r\n", "\n").replace("Active code page: 65001\n", "").replace("\ufeff", "").strip();
        check(r.output.replace("\r\n", "\n").contains(baseline), "100% старих повідомлень verify збережено в тому самому порядку");
        try (Connection c = VerificationStorageService.open(dir.resolve("target/pawnshop.db"))) {
            var rows = VerificationStorageService.snapshot(c);
            check(rows.size() > 5 && rows.stream().noneMatch(v -> v.startsWith("Alternative|") || v.startsWith("RefusalItem|")), "Verify: додаткові договори, без речей невдалих конструкторів");
        }
        byte[] dbBefore = Files.readAllBytes(dir.resolve("target/pawnshop.db"));
        byte[] htmlBefore = Files.readAllBytes(dir.resolve("target/collateral-items.html"));
        for (String[] args : List.of(new String[]{"fault-check"}, new String[]{"unknown"}, new String[]{"all", "extra"})) {
            process(dir, args);
            check(Arrays.equals(dbBefore, Files.readAllBytes(dir.resolve("target/pawnshop.db")))
                    && Arrays.equals(htmlBefore, Files.readAllBytes(dir.resolve("target/collateral-items.html"))), "Аварійний режим не змінює попередні БД/HTML: " + Arrays.toString(args));
        }
    }
    static final class RecordingStorage implements ICollateralItemStorage {
        CollateralItem last; int calls;
        public void initialize() {}
        public void saveCollateralItems(Runnable actions) { actions.run(); }
        public void saveCollateralItem(CollateralItem item) { last = item; calls++; }
        public List<CollateralItem> findAllCollateralItems() { return List.of(); }
    }
    static Object field(Object o, String name) throws Exception {
        var f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o);
    }
    static void injection() throws Exception {
        var spy = new RecordingStorage();
        var rootInjector = com.google.inject.Guice.createInjector(new com.google.inject.AbstractModule() {
            protected void configure() { bind(ICollateralItemStorage.class).toInstance(spy); }
        });
        var borrower = new Borrower("b", "Ім'я");
        check(fails(() -> new LoanAgreement(new LoanAgreement.Parameters("null", borrower,
                item("null-direct", "Річ", "1000"), new BigDecimal("800"), new BigDecimal("840"),
                java.time.LocalDate.of(2026,12,15), x -> false), null)) instanceof IllegalArgumentException,
                "Сам конструктор договору відхиляє null storage");
        for (String state : List.of("Draft", "Ready", "Active", "Rejected", "Redeemed")) {
            var i = item(state, "Річ", "1000");
            var module = new AgreementModule(state, borrower, i, new BigDecimal("800"), new BigDecimal("840"),
                    java.time.LocalDate.of(2026, 12, 15), x -> state.equals("Rejected"));
            var child = rootInjector.createChildInjector(module);
            if (state.equals("Draft")) {
                var constructor = LoanAgreement.class.getConstructor(LoanAgreement.Parameters.class, ICollateralItemStorage.class);
                check(constructor.isAnnotationPresent(com.google.inject.Inject.class), "Конструктор договору позначено @Inject");
                var binding = child.getBinding(LoanAgreement.class);
                check(binding instanceof com.google.inject.spi.ConstructorBinding<?> cb
                        && cb.getConstructor().getMember().equals(constructor),
                        "Guice справді використовує @Inject-конструктор договору, без provider-обходу");
            }
            var a = child.getInstance(LoanAgreement.class);
            var other = child.getInstance(LoanAgreement.class);
            check(a != other && field(a, "storage") == spy, "Несинглтонний договір і спільний сервіс " + state);
            if (state.equals("Rejected")) fails(a::prepare);
            else if (!state.equals("Draft")) { a.prepare(); if (!state.equals("Ready")) a.activate(); if (state.equals("Redeemed")) a.redeem(new BigDecimal("840")); }
            int before = spy.calls; a.saveCollateralItem();
            check(spy.last == i && spy.calls == before + 1 && field(a, "status").equals(state), "Точне одноразове делегування без зміни стану " + state);
        }
        var nullInjector = com.google.inject.Guice.createInjector(new com.google.inject.AbstractModule() {
            @com.google.inject.Provides ICollateralItemStorage provide() { return null; }
        });
        check(fails(() -> nullInjector.createChildInjector(new AgreementModule("null", borrower, item("null", "Річ", "1000"),
                new BigDecimal("800"), new BigDecimal("840"), java.time.LocalDate.of(2026,12,15), x -> false)).getInstance(LoanAgreement.class)) != null, "Null storage відхилено");
        Set<String> getters = new HashSet<>();
        for (var m : LoanAgreement.class.getDeclaredMethods()) if (m.getName().startsWith("get")) {
            getters.add(m.getName()); check(m.getModifiers() == 0, "Пакетний getter " + m.getName());
        }
        check(getters.equals(Set.of("getId", "getPrincipal", "getRepaymentAmount", "getDueDate")), "Рівно чотири погоджені getters");
    }
    static void reports() throws Exception {
        Path report = root.resolve("report.html");
        var items = new ArrayList<>(List.of(item("𐀀", "Опис", "1"), item("\uE000", "Опис", "2"), item("І1", "Опис", "3"),
                item("i1", "Опис", "4"), item("I1", "&<>\"'", "9223372036854775808.01"), item("I", "Префікс", "1")));
        var copy = new ArrayList<>(items); var generator = new CollateralHtmlReport();
        Path db = root.resolve("report-source.db");
        try (Connection c = VerificationStorageService.open(db)) {
            var s = storage(c); save(s, item("foreign-report", "Раніше збережений", "0.01"));
            save(s, items.toArray(CollateralItem[]::new));
            generator.writeReport(s.findAllCollateralItems(), report);
            String all = Files.readString(report);
            check(all.contains("foreign-report") && all.split("<tr><td>", -1).length - 1 == 7, "Звіт із повного читання включає сторонній рядок");
        }
        generator.writeReport(items, report); String html = Files.readString(report);
        check(items.equals(copy) && html.contains("&amp;&lt;&gt;&quot;&#39;") && html.contains("9223372036854775808.01 грн"), "Екранування, точна велика сума, незмінний список");
        int previous = -1;
        for (String id : List.of("I", "I1", "i1", "І1", "\uE000", "𐀀")) {
            int next = html.indexOf("<td>" + id + "</td>"); check(next > previous, "Порядок Unicode та префікса: " + id); previous = next;
        }
        generator.writeReport(List.of(), report);
        check(Files.readString(report).contains("Збережених заставних речей немає") && !Files.readString(report).contains("<td>"), "Порожній звіт та повторна атомарна заміна Windows");
        generator.writeReport(items, report); byte[] before = Files.readAllBytes(report);
        for (boolean existing : List.of(true, false)) for (boolean moveFailure : List.of(true, false)) {
            Path path = existing ? report : root.resolve("absent.html");
            CollateralHtmlReport broken = new CollateralHtmlReport() {
                @Override void writeContent(Path temporary, String content) throws IOException {
                    if (!moveFailure) { Files.writeString(temporary, "частина"); throw new IOException("Контроль часткового запису"); }
                    super.writeContent(temporary, content);
                }
                @Override void publish(Path temporary, Path target) throws IOException {
                    throw new AtomicMoveNotSupportedException(temporary.toString(), target.toString(), "Контроль атомарного переміщення");
                }
            };
            fails(() -> broken.writeReport(items, path));
            check(existing ? Arrays.equals(before, Files.readAllBytes(path)) : !Files.exists(path), "Збій HTML зберігає попередній стан: " + existing + "/" + moveFailure);
            try (var paths = Files.list(root)) { check(paths.noneMatch(p -> p.getFileName().toString().endsWith(".tmp")), "Тимчасовий HTML прибрано"); }
        }
        Path blocked = root.resolve("blocked"); Files.writeString(blocked, "файл");
        fails(() -> generator.writeReport(items, blocked.resolve("report.html"))); check(true, "Недоступний шлях HTML відхилено");
    }
    /** Окремий процес виконує той самий Main.run із контрольованою JDBC-обгорткою. */
    static void pipelineFault(String mode) throws Exception {
        int code = 0;
        Files.createDirectories(Path.of("target"));
        try (Connection real = VerificationStorageService.open(Path.of("target/pawnshop.db"))) {
            var faults = new VerificationStorageService.Faults(real);
            var delegate = storage(faults.connection());
            faults.commitBefore = mode.equals("before"); faults.commitAfter = mode.equals("after"); faults.rollback = mode.equals("rollback");
            if (faults.rollback) VerificationStorageService.failThird(real);
            ICollateralItemStorage wrapped = new ICollateralItemStorage() {
                int calls;
                public void initialize() { delegate.initialize(); }
                public void saveCollateralItem(CollateralItem i) {
                    calls++;
                    if (faults.rollback && calls == 3) throw new IllegalStateException("Первинна помилка третього запису");
                    delegate.saveCollateralItem(i);
                }
                public void saveCollateralItems(Runnable actions) { delegate.saveCollateralItems(actions); }
                public List<CollateralItem> findAllCollateralItems() {
                    if (mode.equals("read")) throw new IllegalStateException("Контроль повного читання після commit");
                    return delegate.findAllCollateralItems();
                }
            };
            var injector = com.google.inject.Guice.createInjector(new com.google.inject.AbstractModule() {
                protected void configure() { bind(ICollateralItemStorage.class).toInstance(wrapped); }
            });
            var main = new Main(injector, wrapped);
            try {
                main.run(mode.equals("registry") ? "verify" : "all");
                if (mode.equals("registry")) {
                    @SuppressWarnings("unchecked") List<LoanAgreement> agreements = (List<LoanAgreement>) field(main, "agreements");
                    Set<String> expected = new HashSet<>();
                    for (var agreement : agreements) expected.add(((CollateralItem) field(agreement, "item")).getId());
                    Set<String> actual = new HashSet<>();
                    for (var i : delegate.findAllCollateralItems()) actual.add(i.getId());
                    check(expected.equals(actual) && expected.size() == agreements.size(), "Реєстр: усі й лише успішно створені договори verify");
                }
            }
            catch (Exception e) { e.printStackTrace(System.err); code = 1; }
            System.out.println("FAULT COUNTS commits=" + faults.commits + " rollbacks=" + faults.rollbacks + " autoTrue=" + faults.autoTrue);
        }
        System.exit(code);
    }
    static void pipelineFailures() throws Exception {
        check(processClass(Files.createDirectory(root.resolve("registry")), "pawnshop.PersistenceVerification", "registry").code == 0, "Повна звірка реєстру verify");
        for (String mode : List.of("before", "after", "rollback", "read", "html")) {
            Path dir = Files.createDirectory(root.resolve("pipeline-" + mode));
            Files.createDirectory(dir.resolve("target"));
            Path html = dir.resolve("target/collateral-items.html");
            if (mode.equals("html")) { Files.createDirectory(html); Files.writeString(html.resolve("old.txt"), "Старий"); }
            else Files.writeString(html, "Старий");
            var result = processClass(dir, "pawnshop.PersistenceVerification", mode);
            check(result.code == 1 && !result.output.contains("Звіт створено"), "Main.run збій " + mode + ": код 1, без успіху HTML");
            check(mode.equals("html") ? Files.readString(html.resolve("old.txt")).equals("Старий") : Files.readString(html).equals("Старий"), "Старий звіт збережено: " + mode);
            if (List.of("before", "after", "rollback").contains(mode)) {
                check(result.output.contains("непідтверджений") && result.output.contains("перевірка БД") && result.output.contains("autoTrue=0"), "Діагностика й відсутність auto-commit після невизначеності: " + mode);
            }
            try (Connection c = VerificationStorageService.open(dir.resolve("target/pawnshop.db"))) {
                var rows = storage(c).findAllCollateralItems();
                check(rows.size() == (List.of("after", "read", "html").contains(mode) ? 4 : 0), "Окрема перевірка БД після збою: " + mode);
            }
            if (mode.equals("html")) { Files.delete(html.resolve("old.txt")); Files.delete(html); }
            var repeat = process(dir, "all"); check(repeat.code == 0 && Files.readString(html).contains("I7"), "Ручний повтор без clean після усунення причини: " + mode);
        }
    }
}

