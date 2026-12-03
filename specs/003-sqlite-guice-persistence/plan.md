# План реалізації: SQLite та Google Guice для прототипу «Ломбард»

**Задача**: `003-sqlite-guice-persistence` | **Дата**: 2026-12-03  
**Git-гілка**: `di` | **Специфікація**: [spec.md](spec.md)  
**Нормативне джерело**: [конституція 2.0.0](../../.specify/memory/constitution.md).

`setup_plan.py --json` визначив каталог задачі через `.specify/feature.json`. Його поле `BRANCH=003-sqlite-guice-persistence` є ідентифікатором функції; фактична Git-гілка за `git branch --show-current` — `di`. Нову гілку не створено.

## Підсумок

Перевести десять наявних Java-типів у стандартну структуру Maven, зберігши пакет `pawnshop`, чотири маршрути, перевірки, дані й старі повідомлення. Після сценаріїв `all`/`verify` кожен успішно створений договір делегує збереження своєї заставної речі інтерфейсу. SQLite-сервіс зберігає весь набір однією транзакцією, після commit читає всі записи; окремий генератор створює автономний HTML із прочитаного списку.

Зафіксовані рішення: композиція `LoanAgreement "0..1" *-- "1" CollateralItem` та Constructor Injection. Guice охоплює нову залежність збереження й допоміжне JDBC-з'єднання. Інші предметні залежності передаються вручну.

Поточний етап завершується фазою 1 проєктування. Код, `pom.xml`, README, UML та `tasks.md` зараз не змінюються.

## Технічний контекст

| Параметр | Рішення |
| --- | --- |
| Мова / версія | Java 21+, Compiler `release=21`, UTF-8; локально Java/Javac 25.0.4 |
| Збирання | Maven 3.10.2; `groupId=ua.edu.pawnshop`, `artifactId=pawnshop`, `version=1.0-SNAPSHOT`, звичайний JAR |
| Залежності | `com.google.inject:guice:7.0.0`, `org.xerial:sqlite-jdbc:3.54.1.0`, штатні транзитивні залежності |
| Плагіни | Maven Compiler Plugin 3.16.0, Exec Maven Plugin 3.8.0; версії зафіксувати в POM |
| Сховище | `target/pawnshop.db`, одна таблиця `collateral_items`, суми як десятковий TEXT |
| Звіт | `target/collateral-items.html`, локальний UTF-8 HTML без зовнішніх ресурсів |
| Тестування | Наявний `verify` і Java-клас `PersistenceVerification` на стандартній бібліотеці; без нового тестового фреймворку |
| Платформа / тип | Консольний одномодульний застосунок, основне приймання Windows/PowerShell; локальний браузер для звіту |
| Продуктивність | Числового SLA немає; один пакет записів, один commit, одне повне читання та формування звіту |
| Масштаб | Один процес, послідовні сценарії; чотири договори в all та додаткові коректні договори у verify |
| Обмеження | Без ORM, пулу з'єднань, сервера, мережі під час виконання та зміни бізнес-правил |

Версії перевірено за офіційними джерелами та Maven Central. Невирішених технічних уточнень немає; рішення й альтернативи наведено в [research.md](research.md).

## Перевірка конституції

Контрольні точки: до фази 0 та повторно після фази 1.

| Принцип | До дослідження | Після проєктування |
| --- | --- | --- |
| I. Мінімальна складність | Пройдено | Один Maven-модуль, таблиця, інтерфейс і реалізація; кожен новий тип має конкретну вимогу |
| II. SRP | Пройдено | Договір — правила й делегування; сервіс — SQL/транзакції; модулі — складання; генератор — HTML; Main — сценарії |
| III. Імітація | Пройдено | Платежі залишаються консольними; реально виконуються дозволені локальні SQLite та звіт |
| IV. Консольне збирання | Пройдено | Java 21+, Maven, точні команди у quickstart; виконання застосунку автономне |
| V. DI / DIP | Пройдено | Storage лише в конструкторі договору; binding у Guice; немає setter/field/static injection, глобального Injector або service locator |
| VI. Мова імен | Пройдено | Ідентифікатори англійською; пояснення, JavaDoc, коментарі українською |
| VII. UML | Пройдено | Заплановано оновлення текстових `docs/class.mmd` і `docs/sequence.mmd` за FR-016–FR-017 під час реалізації |
| VIII. Мова специфікації | Пройдено | Документи планування українською |
| Технічні обмеження | Пройдено | Лише JDK, Maven, Guice, SQLite JDBC; весь SQL тільки в сервісі збереження |

Порушень і необхідності змінювати конституцію немає. Це перевірка проєкту рішення; приймання виконання коду відбудеться після реалізації.

## Структура проєкту

### Документи задачі

```text
specs/003-sqlite-guice-persistence/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── persistence.md
│   └── cli-report.md
└── checklists/                    # наявні матеріали специфікації
```

`tasks.md` створюватиметься окремим процесом speckit-tasks.

### Запланована структура коду

```text
pom.xml
src/
├── main/
│   ├── java/pawnshop/
│   │   ├── Main.java
│   │   ├── PawnshopParticipant.java
│   │   ├── Borrower.java
│   │   ├── Appraiser.java
│   │   ├── Cashier.java
│   │   ├── CollateralItem.java
│   │   ├── LoanAgreement.java
│   │   ├── ICollateralAppraisal.java
│   │   ├── IStolenItemCheck.java
│   │   ├── StolenItemCheckService.java
│   │   ├── ICollateralItemStorage.java
│   │   ├── SqliteCollateralItemStorage.java
│   │   ├── PawnshopModule.java
│   │   ├── AgreementModule.java
│   │   └── CollateralHtmlReport.java
│   └── resources/
└── test/
    ├── java/pawnshop/PersistenceVerification.java
    └── resources/
docs/
├── class.mmd
└── sequence.mmd
target/                           # ігнорується Git; збирання, база, HTML
```

Усі десять наявних типів переносяться з `src/pawnshop/`, пакет зберігається. Каталоги ресурсів мають стандартне призначення; файли без потреби не додавати. Історичні документи 001/002 і решту матеріалів docs не переписувати.

## Фаза 0 — дослідження

Завершено аналіз специфікації, конституції, поточних класів і офіційних API. Відповідно до навички виконано незалежний дослідницький огляд Guice, транзакцій і граничних випадків. Результат — [research.md](research.md): версії, runtime-аргументи, точність грошей, Unicode, транзакції, атомарна заміна HTML і семантика Maven-кодів.

Maven був відсутній у PATH. Встановлено 3.10.2 у `C:\Users\pusto\AppData\Local\Programs\Apache\Maven\apache-maven-3.10.2`, перевірено SHA-512 архіву та успішний `mvn -version`; користувацькі PATH/MAVEN_HOME оновлено. Відкритому терміналу може знадобитися оновлення PATH або перезапуск. Це дозволена користувачем підготовка середовища.

## Фаза 1 — проєктування

### Відповідальності й API

- `ICollateralItemStorage`: `initialize()`, `saveCollateralItem(CollateralItem item)`, `findAllCollateralItems()`, `saveCollateralItems(Runnable saveActions)`. Callback задає неподільний предметний крок без JDBC у контракті; правила — [contracts/persistence.md](contracts/persistence.md).
- `LoanAgreement`: обов'язковий storage останнім аргументом конструктора; новий `saveCollateralItem()` делегує свою річ сервісу. Без SQL, HTML і власного керування транзакцією. П'ять бізнес-станів і чотири пакетні getters не змінюються.
- `CollateralItem`: додати `getDescription()`, зберегти чинну валідацію й оцінювання.
- `SqliteCollateralItemStorage`: constructor injection Connection; весь DDL/UPSERT/SELECT, ідемпотентна схема, керування транзакцією; читання відновлює нові CollateralItem, незалежні від сценарних об'єктів.
- `CollateralHtmlReport`: отримує прочитаний список і Path; сортує копію за Unicode code points, екранує значення, публікує HTML. Без залежності від договорів, Guice і JDBC.
- `Main`: обліковує всі успішно створені договори поточного запуску, включно з Rejected і додатковими договорами verify; невдалі конструктори виключено. Після сценаріїв — один крок збереження, читання, звіт. Старі повідомлення, лічильники й id зберігаються.

### Guice та змінні сценарні дані

1. Main перевіряє аргументи й fault-check до відкриття БД. Для all/verify створює `PawnshopModule` у ресурсному блоці та кореневий `Guice.createInjector(module)`.
2. `PawnshopModule extends AbstractModule implements AutoCloseable` виконує binding інтерфейсу до SQLite-реалізації в singleton-області запуску. Нестатичний `@Provides @Singleton Connection` створює target, відкриває `jdbc:sqlite:` з абсолютним шляхом файла та зберігає ресурс для закриття. SQL у модулі немає. Зовнішній ресурсний блок закриває відкрите з'єднання навіть при помилці побудови Injector/сервісу.
3. Для кожної спроби створення договору Main створює `AgreementModule` із незмінними полями семи наявних аргументів. Модуль не прив'язує Borrower, CollateralItem, суми, дати, IStolenItemCheck або ICollateralAppraisal у Guice.
4. `rootInjector.createChildInjector(agreementModule)` створює дочірній Injector. Нестатичний `@Provides LoanAgreement provideLoanAgreement(ICollateralItemStorage storage)` отримує лише storage від Guice й передає всі аргументи у звичайний конструктор. Provider не singleton; анотація Inject на конструкторі договору не потрібна, бо конструктор викликається provider-методом.
5. Складальник викликає тільки `injector.getInstance(LoanAgreement.class)`; єдине місце конструювання договору — provider. Старі предметні залежності передаються вручну. Injector не передається домену й не зберігається глобально.
6. Негативні перевірки Main очікують точний клас винятку. На межі складання розгорнути ProvisionException лише за однозначної доменної причини IllegalArgumentException/IllegalStateException та повторно кинути початковий виняток із тим самим текстом. Інфраструктурні помилки лишаються неочікуваними. Узгодити й наявну пряму негативну перевірку new LoanAgreement.

### Транзакція «усе або нічого»

Схема готується до сценаріїв. Після їх успішного завершення saveCollateralItems вимикає auto-commit на спільному Connection; callback послідовно викликає `agreement.saveCollateralItem()` для всіх зареєстрованих договорів. Після всіх записів — один commit. Помилка запису, callback або commit означає rollback усіх вставлень та оновлень поточного кроку; нові читання й звіт не виконуються.

Auto-commit відновлюється лише після успішного commit або rollback. Якщо rollback упав, закрити Connection без setAutoCommit(true), щоб не підтвердити незавершені зміни; зберегти первинну помилку й suppressed-помилки очищення. Читання/HTML виконуються після підтвердженого commit поза його обробником rollback: їхні збої не скасовують дані. Statement, ResultSet, потоки та Connection закриваються на всіх шляхах. System.exit викликається тільки після виходу з ресурсних блоків.

### HTML, запуск і приймання

Генератор отримує повний результат findAllCollateralItems, включно зі старими записами; правила формату й помилок — [contracts/cli-report.md](contracts/cli-report.md). Тимчасовий HTML у каталозі звіту повністю записується й закривається, потім атомарно замінює кінцевий файл. Якщо атомарної заміни немає, запуск завершується помилкою без неатомарного fallback; старий файл не видаляється. Підтримку заміни вже наявного звіту перевірити на цільовій Windows.

За [quickstart.md](quickstart.md) перевірити FR-001–FR-022 / SC-001–SC-008: стару поведінку, незалежність Guice-договорів, точність атрибутів, UPSERT, rollback після фактичного запису та збою commit, читання/HTML після commit, старий звіт, порожнє сховище й Unicode. Контрольний Java-клас на стандартній бібліотеці прив'язати через Exec Plugin до фази test; він працює в окремих тимчасових каталогах і завершує Maven невдало при помилці.

Під час реалізації оновити README та обидві UML: композиція, AbstractModule, bindings, provider Connection, child Injector, getInstance, Constructor Injection, старі бізнес-взаємодії, транзакція, читання й HTML. Повторно перевірити конституцію перед прийняттям.

## Обґрунтування складності

Порушень немає. AgreementModule потрібен для різних сценарних аргументів за FR-009 без глобального контексту й додаткової бібліотеки. Callback потрібен для одночасного виконання FR-006, FR-010 і FR-019; окремі commits порушують неподільність. Тимчасовий HTML забезпечує FR-021. Інших архітектурних шарів не заплановано.

## Перевірка результату планування

Фактично виконано `python .specify/scripts/python/setup_plan.py --json`, `git branch --show-current`, `java -version`, `javac -version`, `Get-Command mvn`, `mvn -version`, `git status --short` і `git diff --check`. Цільовий каталог правильний; Git-гілка di; Java/Javac 25.0.4 та Maven 3.10.2 доступні. Окрема перевірка Python підтвердила UTF-8, наявність усіх локальних посилань, парність огорож коду та відсутність шаблонних заглушок у шести документах. Змінені лише нові документи задачі; код не змінювався, Maven-збирання проєкту не запускалося.

Перед- і післяпланові extension hooks перевірено: `.specify/extensions.yml` відсутній, запускати hooks не потрібно. Фази 0–1 завершено.
