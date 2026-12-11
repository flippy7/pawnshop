# Завдання 004 — MVC «Ломбард»

**Вхід**: spec.md, plan.md, contracts/api.md. **Гілка** mvc. Позначка X ставиться лише після перевірки.

## Фаза 1. Підготовка та основи

- [ ] T001 Перенести предметні класи в src/main/java/pawnshop/model/, інфраструктуру в infrastructure/, історичні консольні тести в src/test/practice3/; прибрати застарілий генератор і AgreementModule (FR-021).
- [ ] T002 Додати лише перевірені вебзалежності й Maven execution MvcVerification у pom.xml; перевірити .gitignore для logs004 (FR-001).
- [ ] T003 Створити model/OperationResult.java і FailureReason.java без HTTP; у CollateralItem.java передбачити необроблений вхід для валідації моделлю (FR-005,010).
- [ ] T004 У model/LoanAgreement.java додати фактично використовуваний @Inject-конструктор зі storage та явне налаштування робочої чернетки без автозаписів; зберегти фінансовий конструктор/методи (FR-003,008,014).
- [ ] T005 Доповнити model/ICollateralItemStorage.java й infrastructure/SqliteCollateralItemStorage.java методами CRUD у чинній таблиці; атомарні зміна/читання й обробка збоїв (FR-001,018).

## Фаза 2. US1 — Перегляд

- [ ] T006 [US1] Реалізувати listCollateralItems та синхронізацію колекції у model/LoanAgreement.java, точні суми й упорядкування (FR-004).
- [ ] T007 [US1] Створити view/ApiResponse.java та PawnshopWebView.java: тільки тут HTTP-коди й DTO (FR-012).
- [ ] T008 [US1] Створити controller/PawnshopController.java: конструктор model/view, без SQL/сховища/валідації (FR-011).
- [ ] T009 [US1] Створити infrastructure/WebServer.java та JavalinWebServer.java: статика, GET, JSON в одному адаптері, керований lifecycle (FR-013,020).
- [ ] T010 [US1] Оновити infrastructure/PawnshopModule.java та Main.java: bindings, initialize, getInstance, чернетка WEB-1, ручний контролер, сервер8080 (FR-002,014).
- [ ] T011 [US1] Створити src/main/resources/public/index.html і script.js: GET-таблиця, порожній стан, без автоданих (FR-015).

## Фаза 3. US2 — Додавання

- [ ] T012 [US2] У LoanAgreement.java перевірити обов’язковість, ID, додатну оцінку з максимум двома знаками; відмова без змін (FR-005).
- [ ] T013 [US2] Реалізувати у LoanAgreement.java вставку з перевіркою дубля в транзакції та INSERT у SQLite-сервісі (FR-006,018).
- [ ] T014 [US2] У JavalinWebServer.java оголосити POST, передавати сирі дані через контролер/модель, застосовувати201/400 (FR-011–013).
- [ ] T015 [US2] У public/index.html та script.js зробити форму, fetch, серверне повідомлення й повторний GET; без клієнтської валідації (FR-015,016).

## Фаза 4. US3 — Виправлення та видалення

- [ ] T016 [US3] Реалізувати updateCollateralItem у LoanAgreement.java: незмінний ID, існування, зміна лише опису/оцінки, узгоджена колекція (FR-007,009).
- [ ] T017 [US3] Реалізувати deleteCollateralItem у LoanAgreement.java та точковий DELETE у SQLite-сервісі (FR-009).
- [ ] T018 [US3] Оголосити PUT/DELETE тільки у JavalinWebServer.java, статуси через PawnshopWebView (FR-012,013).
- [ ] T019 [US3] У script.js додати редагування рядка, скасування, readonly ID, підтвердження видалення й GET після відповіді (FR-015,016).

## Фаза 5. US4 — Відмови та оформлення

- [ ] T020 [US4] У LoanAgreement.java заборонити зміни Rejected/Redeemed/неналаштованого контексту; читання доступне (FR-008).
- [ ] T021 [US4] Неправильний JSON у JavalinWebServer.java передавати як порожній вхід, не дублюючи валідацію/повідомлення моделі (FR-013).
- [ ] T022 [US4] Реалізувати офіційний адаптивний стиль public/style.css: рамки, заголовки із зарубками, відмінне видалення/повідомлення, без CDN/анімацій (FR-017).
- [ ] T023 [US4] У script.js застосувати textContent, збереження повідомлення під час GET, видимі стани запиту й помилки мережі; перевірити вузький екран (FR-015–017).

## Фаза 6. Перевірки, UML та інструкції

- [ ] T024 У src/test/java/pawnshop/MvcVerification.java перевірити збережені предметні фінансові правила, @Inject, не-Singleton модель і той самий екземпляр у контролері (FR-014,021).
- [ ] T025 У MvcVerification.java перевірити справжню SQLite, R1–R6, точність, rollback, невизначений результат/збій читання й конкурентний дубль (FR-005–010,018,019).
- [ ] T026 У MvcVerification.java перевірити справжні HTTP GET/POST/PUT/DELETE, коди, malformed JSON, статику, повторний запуск і зайнятий порт; не змінювати робочу БД (SC-001–004).
- [ ] T027 Оновити docs/class.mmd: namespace model/view/controller/infrastructure, чинні класи й композиція0..* (FR-022).
- [ ] T028 Оновити docs/sequence.mmd: box-групи, Guice, повний шлях запиту й успіх/відмова/повторне читання (FR-022).
- [ ] T029 Створити docs/component.puml і відрендерити всі три діаграми в docs/practice4/ (FR-022, SC-005).
- [ ] T030 Оновити README.md: Maven, адреса, маршрути, стиль, правила, початкові дані й збереження SQLite (FR-023).
- [ ] T031 Запустити повне збирання/перевірки, записати точні команди й повні потоки в specs/004-pawnshop-mvc/logs/, результати в validation.md (FR-023).
- [ ] T032 Виконати структурний аудит архітектури та огляд UI; зафіксувати докази всіх FR/SC у validation.md; після реалізації — окремий converge без підміни скріну IDE (SC-001–006).

## Залежності та стратегія

Основи → US1 → US2 → US3 → US4 → приймання. Спочатку окремі тести якості моделі/контрактів, потім повна інтеграція. Файли різних шарів можуть перевірятися незалежно; зміни одного файлу послідовні. MVP — читання US1, повне приймання вимагає всіх історій.

## Матеріали після реалізації

Браузерні скріни, фінальний скрін Codex в IDE та Word-звіт — наступні кроки навчального процесу, не циклічні умови створення коду. Локальний converge оцінює побудовану систему; жоден штучний скрін не замінює відповідь IDE. Готовність цих матеріалів ведеться у report-checklist.md.
