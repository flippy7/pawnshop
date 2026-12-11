# План005 — Python MVC «Ломбард»
Гілка individual;11.12.2026;[специфікація](spec.md). Джерело поведінки legacy-java,задача004. Мета — еквівалентність, без розширення функцій.

## Технічний контекст
Python3.14.0 (установлений),Flask3.1.3,pytest9.2.0;sqlite3/Decimal/date стандартні. Фіксовані залежності requirements.txt та requirements-dev.txt. Windows,локальнийHTTP127.0.0.1:8080,одинконтекстWEB-1. SQLite data/pawnshop.db,ті самі триTEXTколонки. Один RLock моделі захищає повні операції спільного sqlite3.Connection(check_same_thread=False,isolation_level=None). Залежності черезконструктори,ручнийкоріньPawnshopModule,безSingletonдомену. Явних цілей продуктивності немає;навчальний локальнийCRUD.

## Перевірка конституції до/після проєктування
Усі12 принципів пройдено:Iмінімумзалежностей;IIодинобов’язок;IIIлокальнийсервербезавтосценаріїв;IVpip/pytest;VABCіConstructorInjection;VIsnake_case/українська;VIIтекстовіUML;VIIIукраїнськініспецифікації;IXMVCбезFlaskпозадаптером;XSQLусервісі;XIfrozenстатика;XIIєдинийадаптерFlask. АрхівзахищенийSHA256і.gitattributes -textдлябайтовоїстабільностіGitcheckout.

## Структура
legacy-java/src,pom.xml — незмінний еталон.
pawnshop/model/{contracts,participants,collateral_item,loan_agreement,operation_result}.py — усі класи/правила; допоміжні функції Unicode/Decimal у collateral_item.py,не нові сутності.
pawnshop/controller/pawnshop_controller.py — координація.
pawnshop/view/pawnshop_web_view.py — ApiResponse/DTO/статуси.
pawnshop/infrastructure/{sqlite_collateral_item_storage,web_server,flask_web_server,pawnshop_module}.py — чинні реалізації й композиція.
pawnshop/__main__.py — точка входу;public/ — три незмінні файли.
tests/{test_model,test_financial,test_fake_storage,test_storage,test_http,test_composition,test_integrity}.py.
docs/ — актуальні class/sequence/state,crc.md,component;individual/ — SVG/докази.

## Фази й рішення
1. Стабільний архів/статика,requirements/venv; тести пишуться перед реалізацією, початковий збій зберігається.
2. Перенесення домену зDecimal/date і точними повідомленнями. Старий фінансовий конструктор — необов’язкові keyword-параметри того самого LoanAgreement; вебконструктор приймає лишеstorage. JavaCharacter predicates відтворюються явно,не черезstrip().
3. SQLite перевіряє integrity/schema/PRIMARY KEY BINARY,без ремонту. Транзакція BEGIN→action→find_all→commit; snapshotпублікує модель. Rollbackнезмінність,uncertaincommitзакриваєconnectionі500безповтору.
4. FlaskWebServer єдинийімпортFlask/Werkzeug/JSON. json.loads(parse_int=str,parse_float=str) зберігає лексичнітокени;числа/bool відтворюютьJacksoncoercion,об’єкт/масивувідомомуполідаєпорожнійDTO. NaN/Infinityвідхиляються. Viewвизначаєстатуси.
5. make_serverіфоновийпотік дозволяютьstart/await/closeтаport0втестах;OSError/SystemExitприbindперетворюютьсявкерованувідмову. Mainfinallyзакриваєсервер/БД. Контролервручнудістаетусамуналаштованумодель.
6. Тести безJava: fake-storage/реальнаSQLite/HTTP/контракти/хеші. ОкремийодноразовийеталонJavaможегенеруватипаритетніфікстури,алеpytestнепотребуєJDK. Реальнізапити,перезапуск,зайнятийпорт,rollback/commit/конкуренція.
7. UML/CRC/README/повніжурнали,перевіркатаблицівідповідності,локальнийconverge. СкріниWordіфінальнийIDEскрінвідокремленівreport-checklist,нециклічніумовиреалізації.

## Складність
НемаєORM,DIконтейнера,новихтаблиць,UIзалежностейабопереробкисторінки. RLockпотрібендляодногоconnection;локальнийDecimalcontextдляBigDecimalпаритету;абстракціїнаявнівJava.
