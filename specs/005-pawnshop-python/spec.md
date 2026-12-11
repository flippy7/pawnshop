# Специфікація005: перенесення «Ломбарду» на Python

Гілка individual. Створено11.12.2026. РівеньПР№4, максимум15балів. Еталон: задача004 у гілці mvc, коміт558eff0. Вхід: [конкретний промпт](specify-prompt.md). Статус: реалізацію перевірено; фінальний IDE-скрін і остаточний Word ведуться у report-checklist.md.

## Користувацькі сценарії та перевірка

### US1 — Той самий вебоблік (P1)
Працівник відкриває ту саму сторінку й виконує CRUD. Приймання: на порожньому сховищі список порожній; додавання201, читання/зміна/видалення200; R1–R6 відмовляють з тими самими повідомленнями/статусами. Незалежна перевірка — маршрути та браузер.

### US2 — Надійні дані й абстракції (P1)
Працівник перезапускає сервер без втрати речей. Приймання: точні суми й порядок; помилка доcommit відкочується, невизначенийcommit не видається за успіх. Модель проходить ті самі перевірки з підставним сховищем без SQLite. Незалежна перевірка — реальні тимчасові файли й fake-сервіс.

### US3 — Перевірюване перенесення (P2)
Викладач встановлює залежності, виконує одну команду тестів, звіряє таблицю поведінки й документацію. Приймання: legacy-java/ і статика незмінні, для кожного рядка відповідності є доказ; UML/CRC відповідають Python. Незалежна перевірка — маніфест, тести, документація.

## Вимоги

- **FR-001**: продовжити004 у individual як005; Java src/ та pom.xml перемістити без зміни байтів у legacy-java/, зберегти SHA256-маніфест.
- **FR-002**: Python-встановлення/запуск/тести без JDK/Maven; data/pawnshop.db замістьtarget, порт8080, жодних автозаписів.
- **FR-003**: зберегти всі предметні класи й обов’язки004; імена методів/полів Python snake_case. Деталі — legacy-java та таблиця відповідності, без нових правил.
- **FR-004**: зберегти поведінку R1–R6 та фінансові методи з004/spec.md FR-003–010,FR-021. Код legacy має пріоритет, розбіжності документації фіксуються нижче.
- **FR-005**: зберегти GET/POST/PUT/DELETE, JSON-поля, статуси й українські повідомлення004/contracts/api.md; неправильне JSON-тіло проходить через порожній вхід моделі.
- **FR-006**: зберегти MVC/DIP004 FR-011–014,018–020; ABC/Constructor Injection, один PawnshopModule; WebServer→FlaskWebServer; модель не Singleton, SQL лише в чинному сервісі.
- **FR-007**: Decimal/date забезпечують точність сум, двознакове відображення й дати Java; Unicode-порядок і пробільні символи перевіряються за кодом Java.
- **FR-008**: усі три статичні файли004 копіюються побайтово, без змін оформлення/логіки/JSON-контракту.
- **FR-009**: pytest однією командою перевіряє кожне правило з незмінністю даних, кожен маршрут успіх/відмову, модель з fake-сховищем без SQLite, перезапуск і збої транзакції.
- **FR-010**: таблиця відповідності містить кожен клас, маршрут, правило й заміну Java-засобів, посилання на еталон і фактичний тест/ручний доказ.
- **FR-011**: актуалізувати docs/class.mmd,sequence.mmd,state.mmd,crc.md,component.puml; namespace/box чотирьох частин; crc.xlsx/usecase.puml незмінні.
- **FR-012**: README містить встановлення, запуск, тести, маршрути й правила; зберігати повні справжні журнали. Матеріали звіту — окремий checklist.

## Крайові випадки
Порожня БД, дубль/відсутній/зміненийID,невалідна сума,великі точні суми,NBSP таU+0085,malformed JSON/список/null/числові токени,спецсимволи,пошкоджена схема,rollback/commit/read failure,конкурентнийдубль,зайнятийпорт,перезапуск. Успішний HTTP — не лише код, а й точні повідомлення/дані.

## Основні сутності
Ті самі LoanAgreement/CollateralItem/учасники й інтерфейси004; структура зберігання collateral_items(id,description,appraised_value) без змін. Конкретні назви нових модулів і відповідників у таблиці нижче.

## Критерії успіху
- **SC-001**: усі рядки відповідності підтверджено тестом або фактичним ручним доказом.
- **SC-002**: pytest успішний з відсутньою робочою БД та без Java; fake-тест не відкриває SQLite.
- **SC-003**: усі SHA256 legacy/статики збігаються до/після перенесення.
- **SC-004**: браузерний CRUD/відмова та повторний запуск підтверджені; дані живуть уdata/.
- **SC-005**: UML3+state іCRC узгоджені й відрендерені; README відтворюється.

## Уточнення11.12.2026
Користувач обрав Python і рівеньПР№4; окремо погодив Flask/sqlite3/pytest/Decimal, Constructor Injection та незмінну статику. Суми вJSON залишаються рядками, датиISO; корінь композиції ручний. ВебБД нової версії починається порожньою, старі Java-дані не видаляються. Нові бізнес-функції/таблиці/автентифікація/переробкаUI поза обсягом.

## Виявлені історичні розбіжності
docs/state.mmd містив старі camelCase і твердження про обов’язкову оцінену річ у будь-якому Draft; у004 є порожній WEB-1. Оновити пояснення, зберігши фінансові переходи й окрему web-чернетку. Модель не містить фінансового друку, учасники мають збережені консольні повідомлення; запуск їх не викликає. Застарілі433 тести не вважаються доказом005.

## Таблиця відповідності поведінки
Джерело всіх класів: legacy-java/src/main/java/pawnshop/; вимоги004/spec.md та contracts/api.md. Поведінка не перевизначається цією таблицею.

| Елемент Java / поведінка | Python | Перевірка |
| --- | --- | --- |
| PawnshopParticipant — обов’язки коду004 | pawnshop/model/participants.py | tests/test_financial.py |
| Borrower — обов’язки коду004 | pawnshop/model/participants.py | tests/test_financial.py |
| Appraiser — обов’язки коду004 | pawnshop/model/participants.py | tests/test_financial.py |
| Cashier — обов’язки коду004 | pawnshop/model/participants.py | tests/test_financial.py |
| ICollateralAppraisal — обов’язки коду004 | pawnshop/model/contracts.py | tests/test_financial.py |
| IStolenItemCheck — обов’язки коду004 | pawnshop/model/contracts.py | tests/test_financial.py |
| StolenItemCheckService — обов’язки коду004 | pawnshop/model/participants.py | tests/test_financial.py |
| CollateralItem — обов’язки коду004 | pawnshop/model/collateral_item.py | tests/test_model.py |
| LoanAgreement — обов’язки коду004 | pawnshop/model/loan_agreement.py | tests/test_model.py/test_financial.py |
| ICollateralItemStorage — обов’язки коду004 | pawnshop/model/contracts.py | tests/test_fake_storage.py |
| OperationResult — обов’язки коду004 | pawnshop/model/operation_result.py | tests/test_model.py |
| FailureReason — обов’язки коду004 | pawnshop/model/operation_result.py | tests/test_model.py |
| PawnshopController — обов’язки коду004 | pawnshop/controller/pawnshop_controller.py | tests/test_http.py |
| PawnshopWebView — DTO та статуси004 | pawnshop/view/pawnshop_web_view.py | tests/test_http.py |
| ApiResponse — відповідь вигляду004 | pawnshop/view/pawnshop_web_view.py | tests/test_http.py |
| SqliteCollateralItemStorage — обов’язки коду004 | pawnshop/infrastructure/sqlite_collateral_item_storage.py | tests/test_storage.py |
| WebServer — обов’язки коду004 | pawnshop/infrastructure/web_server.py | tests/test_http.py |
| JavalinWebServer→FlaskWebServer — обов’язки коду004 | pawnshop/infrastructure/flask_web_server.py | tests/test_http.py |
| PawnshopModule — обов’язки коду004 | pawnshop/infrastructure/pawnshop_module.py | tests/test_composition.py |
| Main — обов’язки коду004 | pawnshop/__main__.py | tests/test_composition.py |
| GET /api/pawnshop — контракт004 | FlaskWebServer→Controller→Model→View | tests/test_http.py, браузер |
| POST /api/pawnshop — контракт004 | FlaskWebServer→Controller→Model→View | tests/test_http.py, браузер |
| PUT /api/pawnshop/{id} — контракт004 | FlaskWebServer→Controller→Model→View | tests/test_http.py, браузер |
| DELETE /api/pawnshop/{id} — контракт004 | FlaskWebServer→Controller→Model→View | tests/test_http.py, браузер |
| R1 — правило004/spec.md | LoanAgreement | tests/test_model.py/test_fake_storage.py |
| R2 — правило004/spec.md | LoanAgreement | tests/test_model.py/test_fake_storage.py |
| R3 — правило004/spec.md | LoanAgreement | tests/test_model.py/test_fake_storage.py |
| R4 — правило004/spec.md | LoanAgreement | tests/test_model.py/test_fake_storage.py |
| R5 — правило004/spec.md | LoanAgreement | tests/test_model.py/test_fake_storage.py |
| R6 — правило004/spec.md | LoanAgreement | tests/test_model.py/test_fake_storage.py |
| BigDecimal/LocalDate/Guice/JDBC/Maven | Decimal/date/ABC+PawnshopModule/sqlite3/pip | tests/test_composition.py/test_storage.py, README |
| Статика004 | pawnshop/public/ (ті самі байти) | tests/test_integrity.py |
