# Завдання005 — перенесення на Python

Вхід: spec.md, plan.md, contracts/api.md. Гілка individual. Позначки виконання — лише після фактичної перевірки.

## Фаза 1. Основи

- [ ] T001 Перевірити незмінний legacy-java, налаштувати .gitattributes -text і тести хешів у tests/test_integrity.py (FR-001,008,SC-003).
- [ ] T002 Створити requirements.txt, requirements-dev.txt, pytest.ini та окреме .venv-python; оновити .gitignore (FR-002,009).
- [ ] T003 Створити початкові тести моделі/контрактів/fake у tests/ та зберегти реальний початковий збій у logs/ (FR-009).

## Фаза 2. US1 — той самий вебоблік

- [ ] T004 [US1] Перенести CollateralItem, точні Decimal і Java-сумісні Unicode-функції у pawnshop/model/collateral_item.py (FR-003,007).
- [ ] T005 [US1] Перенести інтерфейси та учасників у model/contracts.py і participants.py; фінансові повідомлення незмінні (FR-003,004).
- [ ] T006 [US1] Перенести LoanAgreement з обома способами створення й фінансовими методами у model/loan_agreement.py (FR-003,004).
- [ ] T007 [US1] Реалізувати OperationResult/FailureReason у model/operation_result.py та CRUD/R1–R6 у LoanAgreement (FR-004,007).
- [ ] T008 [US1] Перенести PawnshopController та PawnshopWebView/ApiResponse у controller/ і view/ без Flask/SQL (FR-005,006).
- [ ] T009 [US1] Створити WebServer та FlaskWebServer в infrastructure/: чотири маршрути, JSON-паритет, статика, керований lifecycle (FR-005,006).
- [ ] T010 [US1] Створити PawnshopModule та __main__.py: Constructor Injection, WEB-1, порт8080, закриття ресурсів (FR-002,006).
- [ ] T011 [US1] Скопіювати три файли legacy-java/src/main/resources/public/ у pawnshop/public/ без зміни байтів (FR-008).
- [ ] T012 [US1] Перевірити фінансові класи та всі правила у tests/test_financial.py і test_model.py (FR-003,004,007).
- [ ] T013 [US1] Перевірити реальні HTTP успіхи/відмови/JSON/порожній список у tests/test_http.py (FR-005,SC-004).

## Фаза 3. US2 — дані й абстракції

- [ ] T014 [US2] Перенести чинний SQLite-сервіс в infrastructure/sqlite_collateral_item_storage.py з перевірками схеми й CRUD (FR-006,007).
- [ ] T015 [US2] Зберегти транзакцію, rollback, uncertain commit, snapshot і серіалізацію в SQLite-сервісі та LoanAgreement (FR-006).
- [ ] T016 [US2] Створити підставне сховище та перевірки класу-цілого без SQLite у tests/test_fake_storage.py (FR-009,SC-002).
- [ ] T017 [US2] Перевірити справжню SQLite, точність, схему, rollback/commit/читання й конкуренцію у tests/test_storage.py (FR-007,009).
- [ ] T018 [US2] Перевірити перезапуск/зайнятий порт/корінь композиції у tests/test_http.py та test_composition.py (FR-002,006,009).

## Фаза 4. US3 — перевірюване перенесення

- [ ] T019 [US3] Зіставити Java-поведінку й Python для таблиці у spec.md, за потреби додати еталонні фікстури у tests/fixtures/ (FR-010,SC-001).
- [ ] T020 [US3] Актуалізувати docs/class.mmd і docs/sequence.mmd за Python-кодом із namespace/box (FR-011).
- [ ] T021 [US3] Актуалізувати docs/state.mmd і створити docs/crc.md; crc.xlsx/usecase.puml незмінні (FR-011).
- [ ] T022 [US3] Актуалізувати docs/component.puml і відрендерити діаграми в docs/individual/ (FR-011,SC-005).
- [ ] T023 [US3] Оновити README.md: встановлення/запуск/pytest, data/, маршрути й правила (FR-012,SC-005).
- [ ] T024 [US3] Виконати повні pytest, перевірку хешів/структури; записати повні потоки в logs/ та результати у validation.md (FR-009,012,SC-002,003).
- [ ] T025 [US3] Виконати браузерний CRUD/відмову й перезапуск, зберегти справжні скріни з адресним рядком; завершити зіставлення поведінки (SC-001,004).

## Залежності й приймання
Основи → US1 → US2 → US3. Тести перед кодом; реалізація послідовна для спільних файлів. MVP — US1, повне приймання потребує всіх історій. Незалежні тести різних файлів можна перевіряти окремо; ресурси однієї БД серіалізовані. Фінальний скрін IDE та Word-звіт — окремий report-checklist.md, не циклічні умови реалізації.
