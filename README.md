# «Ломбард» — Python MVC

Індивідуальне завдання, рівень практичної№4 на15балів. Гілка individual, задача005, еталон — Java004 у legacy-java/. Python-версія зберігає класи, R1–R6, маршрути, українські повідомлення й незмінну вебсторінку офіційного стилю. Реальні платежі не виконуються.

## Встановлення, тести й запуск
Потрібен Python3.14 (перевірено3.14.0); команди PowerShell із кореня репозиторію:
```powershell
py -3.14 -m venv .venv-python
.venv-python/Scripts/python -m pip install -r requirements-dev.txt
.venv-python/Scripts/python -m pytest -q
.venv-python/Scripts/python -m pawnshop
```
Адреса: http://localhost:8080/. Зупинка — Ctrl+C. Порт8080 має бути вільним. JDK/Maven для встановлення, тестів і запуску Python не потрібні. Flask3.1.3 та pytest9.2.0 зафіксовані у requirements; перевірений повний набір залежностей — requirements-lock.txt. Для роботи без тестів достатньо requirements.txt. Після встановлення виконання локальне, без CDN або зовнішнього сервера БД.

## Дані й поведінка
SQLite: data/pawnshop.db, чинна таблиця collateral_items(id,description,appraised_value), усі три колонки TEXT. data/ виключена зGit. На першому запуску список порожній; WEB-1/«Навчальний позичальник» — контекст у пам’яті без автозаписів. Перезапуск без видалення data/ зберігає дані. Не видаляйте data/, щоб не втратити записи. Архівна Java-база вtarget/ не використовується й не змінюється.

| Метод | Шлях | Успіх |
| --- | --- | --- |
| GET | /api/pawnshop | 200, список |
| POST | /api/pawnshop | 201 |
| PUT | /api/pawnshop/{id} | 200 |
| DELETE | /api/pawnshop/{id} | 200 |

POST/PUT: `{"id":"L-001","description":"Годинник","appraisedValue":"1500.00"}`. Сума — текст, не float. Відмови400 — правило/дубль/неправильнеJSON,404 — відсутній запис,409 — заборонений стан,500 — збій сховища. GET повертає success/items/message, зміни — success/message. Після дії сторінка повторно читає список.

R1: ID,опис,оцінка обов’язкові; ID без пробілів/роздільників шляху; оцінка додатна з максимум двома знаками. R2: ID унікальний. R3: ID незмінний, PUT body/path збігаються. R4: неналаштований/Rejected/Redeemed забороняє зміни; Draft/Ready/Active дозволяє. R5: відсутня річ не змінюється. R6: видалення наявної речі дозволене заR4.

## Архітектура й залежності
model — LoanAgreement, CollateralItem, учасники, ABC-контракти, OperationResult/FailureReason; controller — PawnshopController; view — PawnshopWebView/ApiResponse і public/. infrastructure — SQLite-сервіс, WebServer/FlaskWebServer і PawnshopModule.

PawnshopModule — єдиний корінь композиції: sqlite3.Connection → SqliteCollateralItemStorage → LoanAgreement через конструктор; WebServer → FlaskWebServer. Main налаштовує WEB-1 і вручну передає ту саму модель та вигляд контролеру. Модель не Singleton. SQL лише у SQLite-сервісі; Flask/Werkzeug/JSON лише в адаптері; ніякої валідації в контролері/JS. Внутрішня адаптація Werkzeug вимикає повторне зайняття порту уWindows.

Модель серіалізує повні операції RLock. Зміна й читання — одна транзакція, колекція публікується післяcommit. Помилка доcommit за успішногоrollback відновлює попередні дані. Невизначенийcommit/невдалийrollback закриває з’єднання без повтору: спочатку окремо перевіртеSQLite, усуньте причину й перезапустіть. Пошкоджена/несумісна база автоматично не ремонтується.

## Перевірка перенесення
pytest використовує тимчасовіSQLite та fake-сховище безSQLite, реальні HTTP на вільних портах, усі R1–R6, збої, конкуренцію, restart, фінансові методи й SHA256.49 еталонних відповідей Java збережено в tests/fixtures/java-http-reference.json; поточний Python проходить їх безJava. Порівнюються коди та JSON-значення, а не несуттєві відступи/порядок ключів. Статика й27 Java-файлів захищені хешами та .gitattributes -text. Історичні433/76 перевірок не оголошуються тестамиPython.

[Специфікація й таблиця відповідності](specs/005-pawnshop-python/spec.md), [промпт](specs/005-pawnshop-python/specify-prompt.md), [план](specs/005-pawnshop-python/plan.md), [завдання](specs/005-pawnshop-python/tasks.md), [приймання](specs/005-pawnshop-python/validation.md), [повні журнали](specs/005-pawnshop-python/logs/).

[Класи](docs/class.mmd), [послідовність](docs/sequence.mmd), [стани](docs/state.mmd), [CRC](docs/crc.md), [компоненти](docs/component.puml), [зображення й скріни](docs/individual/). Фінансові методи збережено, але консольні бізнес-сценарії під час запуску вебсервера не виконуються.
