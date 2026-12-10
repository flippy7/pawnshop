# Навчальна система «Ломбард»

Автономний Java-прототип: подання й оцінювання речі, оформлення договору, консольні імітації видачі, погашення та повернення. Реально виконуються локальне збереження SQLite і формування HTML; платежі та перевірка викрадення залишаються імітаціями. Умови 1000/800/840 — навчальні приклади.

## Збирання та запуск

Потрібні JDK 21+ і Maven 3.10.2 у PATH. Команди PowerShell виконуються з кореня репозиторію, де лежить pom.xml. Залежності Guice 7.0.0 та SQLite JDBC 3.54.1.0 завантажуються Maven під час першого збирання. Після цього застосунок працює без мережі й без сервера БД.

```powershell
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$OutputEncoding = [Console]::OutputEncoding
$env:JAVA_TOOL_OPTIONS = '-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8'
java -version
javac -version
mvn -version
mvn clean verify
if ($LASTEXITCODE -ne 0) { throw 'Збирання або перевірки не пройдено' }
mvn exec:exec
if ($LASTEXITCODE -ne 0) { throw 'Демонстрація неуспішна' }
Get-Item -LiteralPath 'target/pawnshop.db', 'target/collateral-items.html'
Start-Process -FilePath (Resolve-Path -LiteralPath 'target/collateral-items.html').Path
```

`clean` видаляє весь target, включно з БД і звітом. Для збереження попередніх даних повторюйте запуск без clean. `mvn test` виконує явні Java-перевірки у тимчасових каталогах без зміни демонстраційної БД; контрольний клас не потребує -ea.

## Режими та коди

Без аргументів або `all`: чотири старі маршрути — оформлення/викуп, два продовження/викуп, Rejected через викрадення, некоректні дії. Після сценаріїв усі успішно створені договори, включно з Rejected, делегують власну річ спільному сховищу. Одна транзакція завершується commit, потім повне читання SQLite та атомарна публікація звіту.

```powershell
mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main all'
mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main verify'
mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main fault-check'
mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main unknown'
mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main all extra'
mvn test
```

Java-коди: успіх 0; `fault-check` та інфраструктурна помилка 1; невідомі/зайві аргументи 2. Exec запускає окрему JVM. При Java-кодах 1/2 Maven завершується невдало зі своїм кодом (локально 1); код Java видно в повідомленні `Exit value: 1` або `Exit value: 2`. `$LASTEXITCODE` після mvn показує код Maven. Аварійні/некоректні режими не відкривають сховище й не змінюють старі файли.

## Дані та звіт

База — `target/pawnshop.db`, таблиця collateral_items; звіт — `target/collateral-items.html`. Чистий all зберігає I1/I3/I5/I7, опис «Годинник», оцінку 1000.00 грн: чотири рядки HTML. Verify виконує 433 старі перевірки й зберігає також речі додаткових успішних договорів. Речі без договору та невдалі конструктори виключено. Повторний all використовує UPSERT без дублікатів і зберігає сторонні рядки.

HTML містить весь прочитаний набір, український текст, екрановані спеціальні символи, точні суми та порядок кодових точок Unicode. Порожнє сховище дає заголовки й повідомлення. Перегляд локальний, без мережі й сервера. Попередній звіт замінюється лише завершеним файлом атомарно; якщо платформа не підтримує атомарну заміну, запуск завершується помилкою без неатомарного обходу.

Помилка initialize зупиняє виконання до бізнес-сценаріїв. Пошкоджена або несумісна БД автоматично не ремонтується, не мігрується й не замінюється. Помилка запису до підтвердження за успішного rollback відновлює весь попередній набір. Після усунення причини дозволено ручний повтор all/verify без clean. Помилка читання/HTML після commit залишає дані збереженими, старий HTML незмінним; усуньте причину й повторіть запуск без clean.

Виняток commit або невдалий rollback означає непідтверджений результат. З'єднання закривається без відновлення auto-commit, автоматичного повтору немає. Спочатку окремо перевірте фактичний стан SQLite, потім усуньте причину й повторіть запуск вручну без clean. Діагностика зберігає первинну причину та suppressed-помилки очищення.

## Модель і перевірки

Договір отримує ICollateralItemStorage через конструктор. PawnshopModule прив'язує SQLite-сервіс і надає Connection; AgreementModule прив’язує готові сценарні Parameters і LoanAgreement без scope у дочірньому Injector. Guice викликає @Inject LoanAgreement(Parameters, ICollateralItemStorage), який передає перевірки чинному конструктору. Provider створення договору відсутній. Оцінювання та перевірка викрадення передаються вручну. SQL зосереджено лише у сервісі збереження.

[Класи](docs/class.mmd), [послідовність](docs/sequence.mmd), [стани](docs/state.mmd), [варіанти використання](docs/usecase.puml), [CRC](docs/crc.xlsx). [Специфікація 003](specs/003-sqlite-guice-persistence/spec.md), [завдання](specs/003-sqlite-guice-persistence/tasks.md), [приймання](specs/003-sqlite-guice-persistence/validation.md), [журнали](specs/003-sqlite-guice-persistence/logs/).

Ідентифікатори непорожні, без пробілів; регістр значущий. Частки копійки відхиляються без округлення. Повернення речі не знищує об'єкт. Дата звернення фіксована: 2026-11-15. Проценти, штрафи, здача, часткове погашення й прострочення не підтримуються. Історичні [матеріали 002](specs/002-pawnshop-prototype/validation.md) описують попередній етап.
