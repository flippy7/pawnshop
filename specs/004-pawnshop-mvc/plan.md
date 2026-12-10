# План реалізації: MVC-вебінтерфейс «Ломбард»

**Гілка** mvc. **Дата** 2026-12-11. **Специфікація** [spec.md](spec.md).

## Підсумок
Перетворити консольний прототип у локальний MVC-застосунок. Не додавати таблиць або нового сервісу SQLite. Внести погоджену зміну композиції до списку речей. Зберегти предметні методи, але замінити Main й застарілий генератор HTML. Нові контролер/вигляд незалежні від Javalin; усі маршрути й JSON в одному адаптері.

## Технічний контекст
- Java release 21, фактичний JDK 25.0.4; Maven 3.10.2.
- Guice 7.0.0 і SQLite JDBC 3.54.1.0 залишаються; Javalin 6.7.0, Jackson Databind 2.18.3, slf4j-simple 2.0.17.
- ОС Windows; локальний сервер 127.0.0.1:8080, без авторизації/зовнішніх API; один робочий контекст.
- База target/pawnshop.db, єдина чинна таблиця collateral_items. Тести — окремі тимчасові файли, сервер на вільному порту.
- Перевірки: Java-контрольний клас MvcVerification, java.net.http.HttpClient, реальна SQLite, структурний аудит і браузер. Додаткова тестова бібліотека не потрібна.
- UI — локальні HTML/CSS/JS, офіційний стиль; без CDN та UI-бібліотек, як обрав користувач.
- Обсяг — локальний навчальний CRUD; немає цілей навантаження чи виміряного code coverage.

## Перевірка конституції — до й після проєктування
I/II: тільки потрібні класи, обов’язки розділено. III/IV: локальні HTTP/SQLite, звичайний серверний запуск. V: storage в @Inject-конструкторі, WebServer binding, контролер вручну отримує модель/вигляд. VI/VIII: українські пояснення й специфікація. VII: джерела трьох UML у docs. IX: модель не знає HTTP, контролер не знає SQL/сховище, вигляд не знає Javalin. X: валідація на сервері, БД — джерело істини. XI: власний CSS, різні повідомлення/видалення. XII: тільки JavalinWebServer використовує Javalin/JSON. Порушень після проєктування не залишилось.

## Структура
src/main/java/pawnshop/Main.java — складання й запуск.
src/main/java/pawnshop/model/ — предметні класи 003, ICollateralItemStorage, OperationResult, FailureReason.
src/main/java/pawnshop/controller/PawnshopController.java — тонкий контролер.
src/main/java/pawnshop/view/ — PawnshopWebView, ApiResponse та DTO без JSON-анотацій.
src/main/java/pawnshop/infrastructure/ — чинний SqliteCollateralItemStorage, PawnshopModule, WebServer, JavalinWebServer.
src/main/resources/public/ — index.html, style.css, script.js.
src/test/java/pawnshop/MvcVerification.java — актуальні перевірки.
src/test/practice3/ — збережені історичні перевірки консолі поза активним Maven source root.
docs/class.mmd, sequence.mmd, component.puml і practice4/ — поточні UML та зображення.

## Фаза 0 — дослідження
Окреме дослідження підтвердило наявні версії та API Javalin 6.7.0 через Maven Central і вихідний код. Рішення — research.md. Невирішених технічних питань немає.

## Фаза 1 — проєктування
1. Предметні класи переміщуються в model без зміни фінансових правил. LoanAgreement отримує @Inject-конструктор тільки зі storage для робочої чернетки; чинний фінансовий конструктор зберігається. Зайві AgreementModule/Parameters для консольного складання більше не потрібні. Main отримує модель з root Injector і явно задає WEB-1 та навчального позичальника. Немає фіктивної заставної речі або автозаписів у БД.
2. CollateralItem має фабрику необробленого вхідного об’єкта, яка не перевіряє значення й не кидає доменних відмов. Контролер створює цей об’єкт; LoanAgreement валідовує його в чинний CollateralItem і точну BigDecimal. Інакше старий валідуючий конструктор змусив би контролер виконувати правила.
3. ICollateralItemStorage доповнюється existsById/insert/update/delete. SQL тільки в чинному сервісі. INSERT не UPSERT. Модель синхронізує всю операцію; перевірки наявності, зміна й повне читання виконуються в callback однієї транзакції, а колекція публікується лише після commit. findAll дозволяється в поточній транзакції для знімка, але не після невизначеного результату.
4. OperationResult містить успіх/FailureReason/повідомлення/список; контролер лише викликає модель й вигляд. PawnshopWebView одноосібно визначає HTTP-код і DTO. Збої сховища не маскуються під успіх.
5. JavalinWebServer реалізує WebServer, реєструє чотири маршрути, статику /public, JSON mapper. Неправильне/порожнє тіло перетворюється на порожній вхід і проходить валідацію моделі. Вебадаптер не створює предметних повідомлень. close() зупиняє Javalin, CountDownLatch підтримує awaitTermination(). Для тестів start(...,0)/port().
6. Main викликає storage.initialize(), injector.getInstance(LoanAgreement.class), початкове налаштування, new PawnshopController(model,new PawnshopWebView()), отримує WebServer з Injector і запускає 8080. Shutdown hook звільняє ресурси, очікування живе до Ctrl+C. Жодних бізнес-сценаріїв чи вводу у консолі.
7. HTML має novalidate та текстові поля без клієнтських предметних обмежень; JS передає сирі значення, відображає message, заново GET-ить список. DOM — textContent, без вставки даних як HTML. Редагування робить ID readOnly як UX; сервер все одно перевіряє ID. Видалення має підтвердження. CSS адаптивний, без анімацій.

## Перевірка та приймання
Див. contracts/api.md і quickstart.md. Включити успішний CRUD, усі R1–R6, malformed JSON, точність/український текст/XSS, реальні HTTP-коди, збереження після перезапуску, неочищення даних, transaction rollback та конкурентне дублювання. Предметні фінансові методи перевірити окремо. Історичні 433 консольні перевірки не оголошувати результатом 004: консольний контракт навмисно замінено.

## Обґрунтування складності
Немає нових таблиць, ORM, сервісів збереження, CSS-фреймворків чи build-систем. OperationResult/ApiResponse потрібні для розмежування домену й HTTP. Необроблений input у CollateralItem необхідний, щоб контролер не валідовував. Синхронізація моделі потрібна для єдиного SQLite Connection.
