# 7.3. Фрагменти коду — оновлення 2026-12-11

@Inject стоїть на конструкторі LoanAgreement та фактично використовується Guice.

## Модуль сховища

Джерело: `src/main/java/pawnshop/PawnshopModule.java`.

Інтерфейс прив’язано до SQLite-реалізації, @Provides надає Connection.

```java
package pawnshop;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.io.IOException;

/** Складання сховища та володіння єдиним з'єднанням у межах запуску. */
public final class PawnshopModule extends AbstractModule implements AutoCloseable {
    private Connection connection;

    @Override protected void configure() {
        bind(ICollateralItemStorage.class).to(SqliteCollateralItemStorage.class).in(Singleton.class);
    }

    @Provides @Singleton
    Connection provideConnection() {
        try {
            Path path = Path.of("target", "pawnshop.db").toAbsolutePath();
            Files.createDirectories(path.getParent());
            connection = DriverManager.getConnection("jdbc:sqlite:" + path);
            return connection;
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Відкриття SQLite не вдалося", e);
        }
    }

    @Override public void close() throws SQLException {
        if (connection != null && !connection.isClosed()) connection.close();
    }
}
```

## Сценарний модуль

Джерело: `src/main/java/pawnshop/AgreementModule.java`.

Готові Parameters прив’язуються через toInstance. Явний binding LoanAgreement використовує @Inject-конструктор, без provider-методу.

```java
package pawnshop;

import com.google.inject.AbstractModule;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Незмінні сценарні аргументи одного договору; старі залежності передаються вручну. */
public final class AgreementModule extends AbstractModule {
    private final LoanAgreement.Parameters parameters;

    public AgreementModule(String id, Borrower borrower, CollateralItem item, BigDecimal principal,
            BigDecimal repaymentAmount, LocalDate dueDate, IStolenItemCheck checkService) {
        parameters = new LoanAgreement.Parameters(id, borrower, item, principal, repaymentAmount, dueDate, checkService);
    }

    @Override protected void configure() {
        bind(LoanAgreement.Parameters.class).toInstance(parameters);
        bind(LoanAgreement.class);
    }
}
```

## Інтерфейс сховища

Джерело: `src/main/java/pawnshop/ICollateralItemStorage.java`.

Домен працює через цей інтерфейс, без JDBC.

```java
package pawnshop;

import java.util.List;

/** Предметне сховище застави; не відкриває JDBC доменним об'єктам.
 * Некоректні аргументи дають IllegalArgumentException, інфраструктурні збої —
 * IllegalStateException зі збереженою причиною. */
public interface ICollateralItemStorage {
    /** Перевіряє цілісність і сумісність та створює відсутню таблицю; поза транзакційним кроком. */
    void initialize();
    /** Виконує ненульовий callback синхронно рівно один раз в одній транзакції.
     * Вкладення заборонене. Помилка спричиняє rollback; невизначений commit або
     * невдалий rollback вимагає закриття та окремої перевірки БД без повтору. */
    void saveCollateralItems(Runnable saveActions);
    /** Зберігає валідну оцінену річ лише всередині кроку, без окремого commit. */
    void saveCollateralItem(CollateralItem item);
    /** Повертає всі незалежні об'єкти після завершення кроку або відмовляє повністю. */
    List<CollateralItem> findAllCollateralItems();
}
```

## Constructor Injection у договорі

Джерело: `src/main/java/pawnshop/LoanAgreement.java`.

Guice справді викликає цей конструктор. Parameters містить задані вручну сценарні дані. Перевірки аргументів виконує чинний делегований конструктор.

```java
@Inject
    public LoanAgreement(Parameters parameters, ICollateralItemStorage storage) {
        this(parameters.id(), parameters.borrower(), parameters.item(), parameters.principal(),
                parameters.repaymentAmount(), parameters.dueDate(), parameters.checkService(), storage);
    }
```

## Незмінні параметри договору

Джерело: `src/main/java/pawnshop/LoanAgreement.java`.

Це вкладений record, а не додатковий предметний сервіс.

```java
public record Parameters(String id, Borrower borrower, CollateralItem item, BigDecimal principal,
                             BigDecimal repaymentAmount, LocalDate dueDate, IStolenItemCheck checkService) {}
```

## Делегування збереження

Джерело: `src/main/java/pawnshop/LoanAgreement.java`.

Договір викликає лише метод ICollateralItemStorage.

```java
public void saveCollateralItem() { storage.saveCollateralItem(item); }
```

## Constructor Injection у SQLite-сервісі

Джерело: `src/main/java/pawnshop/SqliteCollateralItemStorage.java`.

Connection також впроваджується через конструктор.

```java
@Inject public SqliteCollateralItemStorage(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }
```

## SQL-збереження

Джерело: `src/main/java/pawnshop/SqliteCollateralItemStorage.java`.

Параметризований UPSERT збережено без змін.

```java
@Override public void saveCollateralItem(CollateralItem item) {
        ready();
        if (!saving) throw new IllegalStateException("Одиничний запис дозволено лише всередині кроку збереження");
        if (item == null) throw new IllegalArgumentException("Річ не задано");
        CollateralItem validated = new CollateralItem(item.getId(), item.getDescription());
        validated.setAppraisedValue(item.getAppraisedValue());
        try (PreparedStatement s = connection.prepareStatement("INSERT INTO collateral_items(id,description,appraised_value) VALUES(?,?,?) ON CONFLICT(id) DO UPDATE SET description=excluded.description,appraised_value=excluded.appraised_value")) {
            s.setString(1, validated.getId()); s.setString(2, validated.getDescription());
            s.setString(3, validated.getAppraisedValue().setScale(2, RoundingMode.UNNECESSARY).toPlainString()); s.executeUpdate();
        } catch (SQLException e) { throw new IllegalStateException("Запис заставної речі " + item.getId() + " не вдався", e); }
    }
```

## Створення контейнера в main

Джерело: `src/main/java/pawnshop/Main.java`.

Кореневий Injector створює спільне сховище й з’єднання.

```java
public static void main(String[] args) {
        int code = 0;
        try {
            if (args.length > 1 || (args.length == 1 && !Set.of("all", "verify", "fault-check").contains(args[0]))) {
                System.err.println("Допустимі режими: all, verify, fault-check; не більше одного аргументу");
                code = 2;
            } else {
                String mode = args.length == 0 ? "all" : args[0];
                if (mode.equals("fault-check")) {
                    System.out.println("Контроль неочікуваної помилки");
                    throw new IllegalStateException("Контрольована аварія");
                }
                try (PawnshopModule module = new PawnshopModule()) {
                    com.google.inject.Injector root = com.google.inject.Guice.createInjector(module);
                    ICollateralItemStorage storage = root.getInstance(ICollateralItemStorage.class);
                    storage.initialize();
                    new Main(root, storage).run(mode);
                }
            }
        } catch (Exception | AssertionError e) {
            System.err.println("Неочікувана помилка: " + e.getMessage());
            e.printStackTrace(System.err);
            code = 1;
        }
        if (code != 0) System.exit(code);
    }
```

## Отримання договору

Джерело: `src/main/java/pawnshop/Main.java`.

Дочірній Injector забезпечує окремі Parameters для кожного договору.

```java
private LoanAgreement obtainAgreement(String id, Borrower owner, CollateralItem item,
            BigDecimal principal, BigDecimal repayment, LocalDate due, IStolenItemCheck service) {
        try {
            return injector.createChildInjector(new AgreementModule(id, owner, item, principal, repayment, due, service))
                    .getInstance(LoanAgreement.class);
        } catch (com.google.inject.ProvisionException e) {
            if (e.getErrorMessages().size() == 1) {
                Throwable cause = e.getErrorMessages().iterator().next().getCause();
                if (cause != null && cause.getClass() == IllegalArgumentException.class)
                    throw (IllegalArgumentException) cause;
            }
            throw e;
        }
    }
```

## Збереження та HTML

Джерело: `src/main/java/pawnshop/Main.java`.

Після сценаріїв виконується один commit, читання й створення HTML.

```java
void run(String mode) throws IOException {
        if (mode.equals("verify")) verify(); else demonstrate();
        storage.saveCollateralItems(() -> agreements.forEach(LoanAgreement::saveCollateralItem));
        List<CollateralItem> saved = storage.findAllCollateralItems();
        new CollateralHtmlReport().writeReport(saved, java.nio.file.Path.of("target", "collateral-items.html"));
        System.out.println("Збереження завершено. Звіт створено: target/collateral-items.html");
    }
```
