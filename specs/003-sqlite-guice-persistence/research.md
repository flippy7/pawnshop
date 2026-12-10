# Дослідження: SQLite та Google Guice

**Дата**: 2026-12-03 | **Задача**: `003-sqlite-guice-persistence`  
Джерела вимог: [spec.md](spec.md), [конституція](../../.specify/memory/constitution.md), поточні `src/pawnshop/`, UML та README. Архітектурні рішення нижче — висновки для цього проєкту; офіційні посилання підтверджують властивості технологій.

## 1. Java, Maven та залежності

**Рішення**: ціль компіляції Java 21; локально використовувати JDK 25.0.4. Зафіксувати Maven 3.10.2, Guice 7.0.0, SQLite JDBC 3.54.1.0, Compiler Plugin 3.16.0 та Exec Plugin 3.8.0. Брати звичайний JDBC JAR із нативними бібліотеками, зі штатними транзитивними залежностями.

**Обґрунтування**: задані технології й відтворюване збирання без SQLite-сервера. Версії перевірено за сторінками проєктів і Maven Central; це обраний набір, а не вимога автоматичного оновлення.

**Розглянуті альтернативи**: Java 17 не відповідає запиту; Maven 4 preview зайвий; ORM, AssistedInject, вебфреймворк і додаткова тестова бібліотека не потрібні.

**Джерела**: [Maven](https://maven.apache.org/download.cgi), [Guice releases](https://github.com/google/guice/releases), [SQLite JDBC](https://github.com/xerial/sqlite-jdbc), [Compiler Plugin](https://maven.apache.org/plugins/maven-compiler-plugin/), [Exec Plugin](https://www.mojohaus.org/exec-maven-plugin/exec-mojo.html). Додатково прочитано `maven-metadata.xml` кожного артефакту на `repo.maven.apache.org/maven2/`.

**Фактична перевірка**: спочатку Get-Command mvn не знаходив Maven. Завантажено binary ZIP 3.10.2 з Maven Central, SHA-512 збігається з опублікованою сумою. Встановлено в `C:\Users\pusto\AppData\Local\Programs\Apache\Maven\apache-maven-3.10.2`, доповнено користувацькі PATH/MAVEN_HOME. Get-Command mvn знайшов bin/mvn.cmd; mvn -version завершився кодом 0: Maven 3.10.2, Java 25.0.4, Windows 11 amd64. Javac — 25.0.4. Проєкт Maven ще не збирався: POM належить реалізації.

## 2. Guice та сценарні аргументи

**Рішення**: кореневий PawnshopModule прив'язує тільки новий storage та надає singleton Connection. Для кожного договору — AgreementModule із незмінними сценарними аргументами та дочірній Injector. Модуль прив’язує LoanAgreement.Parameters через toInstance і явно LoanAgreement без scope. Guice безпосередньо викликає @Inject LoanAgreement(Parameters, ICollateralItemStorage). Складальник викликає injector.getInstance(LoanAgreement.class).

**Обґрунтування**: після уточнення користувача від 2026-12-11 потрібний фактичний виклик @Inject-конструктора доменного договору. Незмінний вкладений record об’єднує сім сценарних значень без додаткової бібліотеки й bindings старих сервісів. Дочірні Injector ізолюють ці значення та успадковують спільне сховище. Механізм відповідає [Guice Constructor Injection](https://github.com/google/guice/wiki/Injections#constructor-injection).

**Розглянуті альтернативи**: bindings старих залежностей розширюють FR-008–FR-009; mutable context/ThreadLocal приховує залежності; AssistedInject додає бібліотеку; окремі з'єднання для договорів ускладнюють транзакцію; new у складальнику порушує FR-009.

**Сумісність**: зберегти інкременти serial. Main.expect порівнює точний клас помилки: контрольовано розгорнути доменну причину ProvisionException без зміни типу/тексту. Узгодити пряму негативну перевірку new LoanAgreement. Не додавати getters договору: перевіряється точний набір із чотирьох; достатньо saveCollateralItem та getter опису речі. У verify зберігаються також додаткові успішно створені договори.

## 3. Контракт і транзакція

**Рішення**: initialize, предметні save/findAll та `saveCollateralItems(Runnable saveActions)`. Main у callback викликає збереження кожного договору; SQLite-сервіс обрамляє callback однією JDBC-транзакцією. Весь SQL, включно зі схемою, належить сервісу.

**Обґрунтування**: виконує вимогу делегування договором разом із неподільністю всього набору, без JDBC у домені або SQL у Main.

**Розглянуті альтернативи**: commit одиничних save лишає часткові дані; передавання сервісу списку договорів створює зайвий зв'язок; пряме збереження речей зі складальника обходить FR-006/FR-010; окремий UnitOfWork не потрібний.

**Межі збоїв**: setAutoCommit(false), усі записи, commit. До фактичного підтвердження помилка означає спробу rollback, без читання/HTML; повернення до початкового стану гарантується за успішного rollback. Виняток commit може мати невизначений результат: навіть успішний наступний rollback не доводить скасування можливого commit. Для невизначеного commit/невдалого rollback — закриття без відновлення auto-commit, код 1, без повтору записів і звіту, українська діагностика етапу й непідтвердженого результату з потребою окремої перевірки БД за FR-019. Після commit збої читання/HTML не запускають rollback. Після невдалого rollback не вмикати auto-commit: це може підтвердити активну транзакцію; закрити з'єднання, зберегти початкову та suppressed-помилки. [JDBC Connection](https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/Connection.html).

## 4. Точні гроші та UPSERT

**Рішення**: `collateral_items`: `id TEXT PRIMARY KEY COLLATE BINARY NOT NULL`, `description TEXT NOT NULL`, `appraised_value TEXT NOT NULL`. Запис через JDBC setString після setScale(2, UNNECESSARY).toPlainString, читання getString → BigDecimal. UPSERT оновлює опис/оцінку лише точного id.

**Обґрунтування**: TEXT уникає числових перетворень SQLite і нового обмеження діапазону BigDecimal. BINARY розрізняє I1/i1 без нормалізації. [Типи SQLite](https://www.sqlite.org/datatype3.html), [UPSERT](https://www.sqlite.org/lang_upsert.html).

**Розглянуті альтернативи**: REAL/double неточні; NUMERIC affinity може перетворити текст на число; INTEGER копійок обмежує діапазон long; INSERT OR REPLACE має зайву семантику видалення/вставлення.

## 5. Unicode та джерело звіту

**Рішення**: відновити нові CollateralItem зі всіх рядків SQLite; генератор сортує копію списку явним лексикографічним порівнянням String.codePoints, коротший префікс раніше. Контрольні id — I1, i1, І1, U+E000, U+10000.

**Обґрунтування**: FR-022 задає кодові точки; String.compareTo порівнює UTF-16 і може давати інший порядок для supplementary characters. Явний компаратор не залежить від порядку SQL. [Java String](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/String.html).

**Розглянуті альтернативи**: порядок вставлення нестабільний; Collator задає мовні правила; звіт зі сценарних об'єктів пропускає записи попередніх запусків.

## 6. Публікація HTML

**Рішення**: UTF-8, lang=uk, meta charset, екранування &, <, > та обох видів лапок, суми з двома знаками й грн. Записати/закрити тимчасовий файл у каталозі звіту, потім Files.move з ATOMIC_MOVE та REPLACE_EXISTING. Непідтримувана атомарна заміна — помилка без неатомарного fallback і без попереднього видалення старого файла.

**Обґрунтування**: кінцевий файл не змінюється до публікації завершеного звіту. Заміна існуючого target при ATOMIC_MOVE залежить від файлового провайдера; перевірити повторну заміну на Windows. Це платформне обмеження, а не вже пройдений тест. [Java Files.move](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/Files.html).

**Розглянуті альтернативи**: прямий запис обрізає старий звіт; видалення старого перед перейменуванням порушує FR-021; копіювання без атомарності не дає гарантії; шаблонізатор зайвий.

## 7. Maven-запуск і перевірки

**Рішення**: exec:exec запускає окрему JVM через java.home/bin/java з classpath залежностей. Default arguments викликають Main без аргументів, exec.args дозволяє всі старі режими. Не вносити 1/2 у successCodes. Maven має власний код помилки; фактичний код дочірнього процесу видно в діагностиці Exec. Окреме execution тестового Java-класу зі стандартною бібліотекою та test classpath прив'язати до фази test.

**Обґрунтування**: зберігається System.exit застосунку без завершення JVM Maven. Тестовий фреймворк не додається до дозволеного набору. [Exec Maven Plugin](https://www.mojohaus.org/exec-maven-plugin/exec-mojo.html).

**Розглянуті альтернативи**: exec:java запускає main у JVM Maven; fat JAR вимагає додаткового пакування; shell-компіляція обходить Maven-керування залежностями.

## Результат фази 0

Усі технічні питання вирішено. Відповідність конституції перевірено до та після дизайну. Реальну інтеграцію, rollback і файлову заміну перевіряти після реалізації за [quickstart.md](quickstart.md).

## Уточнення після перевірки якості вимог

CHK020 та CHK023 узгоджено за прямою вказівкою користувача: ручний повтор без clean за правилами spec.md; до повтору після невизначеного commit/невдалого rollback — окрема перевірка БД. Initialize перевіряє цілісність і сумісність схеми до змін; автоматичний ремонт/міграція заборонені. Критерії сумісності — у data-model.md, SQL-перевірки — виключно у сервісі. Це доповнення проєктних рішень, не нова фактична перевірка технологій або виконання коду.
