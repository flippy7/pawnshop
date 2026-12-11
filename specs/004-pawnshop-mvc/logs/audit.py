"""Структурна перевірка меж MVC та збереження початкових навчальних даних."""
from pathlib import Path
import re, sqlite3, json

root=Path(__file__).resolve().parents[3]
source=root/'src/main/java/pawnshop'
checks=[]
def check(name,value):
    checks.append({'check':name,'pass':bool(value)})
    print(('PASS: ' if value else 'FAIL: ')+name)
files=list(source.rglob('*.java'))
adapters=[p.name for p in files if re.search(r'import (?:io\.javalin|com\.fasterxml\.jackson)',p.read_text(encoding='utf-8'))]
check('Javalin/Jackson тільки в одному адаптері',adapters==['JavalinWebServer.java'])
sql=[p.name for p in files if re.search(r'"(?:SELECT |INSERT |UPDATE |DELETE |CREATE TABLE|PRAGMA )',p.read_text(encoding='utf-8'))]
check('SQL лише у SQLite-сервісі',sql==['SqliteCollateralItemStorage.java'])
model='\n'.join(p.read_text(encoding='utf-8') for p in (source/'model').glob('*.java'))
check('Модель не залежить від HTTP/контролера/вигляду',not re.search(r'io\.javalin|com\.fasterxml|java\.net\.http|pawnshop\.(view|controller|infrastructure)|ApiResponse',model))
controller=(source/'controller/PawnshopController.java').read_text(encoding='utf-8')
check('Контролер без сховища, SQL, фреймворку та валідації',not re.search(r'ICollateralItemStorage|java\.sql|io\.javalin|validate|isBlank|BigDecimal|\.matches\(',controller))
view=(source/'view/PawnshopWebView.java').read_text(encoding='utf-8')
check('Вигляд має всі статуси відмов',all(str(i) in view for i in [400,404,409,500]))
loan=(source/'model/LoanAgreement.java').read_text(encoding='utf-8')
check('Inject-конструктор, без Singleton домену','@Inject' in loan and '@Singleton' not in model)
module=(source/'infrastructure/PawnshopModule.java').read_text(encoding='utf-8')
check('Обидва інтерфейси прив’язані Guice',all(s in module for s in ['bind(ICollateralItemStorage.class).to(SqliteCollateralItemStorage.class)','bind(WebServer.class).to(JavalinWebServer.class)']))
main=(source/'Main.java').read_text(encoding='utf-8')
check('Модель із Injector і ручний контролер',all(s in main for s in ['getInstance(LoanAgreement.class)','new PawnshopController(model,new PawnshopWebView())','server.start(controller,8080)']))
check('У Main немає консольних бізнес-сценаріїв',not re.search(r'Scanner|\.prepare\(|\.activate\(|\.redeem\(|CollateralHtmlReport',main))
js=(root/'src/main/resources/public/script.js').read_text(encoding='utf-8')
html=(root/'src/main/resources/public/index.html').read_text(encoding='utf-8')
check('JS без HTML-ін’єкції й предметних перевірок',not re.search(r'innerHTML|\.style\.|parseFloat|Number\(|\.matches\(|\.test\(',js))
check('Форма без обмежень, що обходять модель','novalidate' in html and not re.search(r'\s(?:required|pattern|min)=?',html))
check('Нових SQL-сервісів немає',len(list(source.rglob('*Storage.java')))==2)
for name in ['class','sequence','component']:
    svg=root/f'docs/practice4/{name}.svg'
    check('Відрендерено '+name,svg.exists() and '<svg' in svg.read_text(encoding='utf-8'))
with sqlite3.connect(root/'target/pawnshop.db') as db:
    rows=db.execute('SELECT id,description,appraised_value FROM collateral_items ORDER BY id').fetchall()
backup=root.parent.parent/'prak4/pawnshop-before-clean.db'
if backup.exists():
    with sqlite3.connect(backup) as db: before=db.execute('SELECT id,description,appraised_value FROM collateral_items ORDER BY id').fetchall()
    check('Початкові 31 запис збережено після браузерної демонстрації',rows==before and len(rows)==31)
else: check('Резервна копія доступна для зіставлення',False)
check('Навчальний DEMO-004 прибрано після демонстрації',not any(r[0]=='DEMO-004' for r in rows))
report={'passed':sum(x['pass'] for x in checks),'total':len(checks),'checks':checks}
(Path(__file__).parent/'architecture-audit.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
raise SystemExit(0 if all(x['pass'] for x in checks) else 1)
