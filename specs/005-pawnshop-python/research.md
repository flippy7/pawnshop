# Дослідження005

Окремий дослідницький агент перевірив первинні джерела. Flask3.1.3 та pytest9.2.0 сумісні зі встановленим Python3.14.0. Стек погоджено користувачем.

| Рішення | Обґрунтування і джерело |
| --- | --- |
| Flask3.1.3 | Мінімальний адаптер для наявних маршрутів; Python>=3.9. https://pypi.org/pypi/Flask/json та https://flask.palletsprojects.com/en/stable/installation/ |
| pytest9.2.0 | Параметризовані перевірки й тимчасові каталоги; Python>=3.10. https://pypi.org/pypi/pytest/json |
| sqlite3 | Ті самі TEXT-колонки й SQL без ORM. Явні BEGIN/commit/rollback, check_same_thread=False плюс RLock. https://docs.python.org/3.14/library/sqlite3.html |
| Decimal | Локальний context достатньої точності й trap Inexact зберігають великі BigDecimal-суми. https://docs.python.org/3.14/library/decimal.html |
| JSON у вебадаптері | get_json може дати415, тоді як Java очікує400 через модель. Rawbody/json.loads з точними числовими токенами зберігає контракт. https://flask.palletsprojects.com/en/stable/api/ |
| Керований Werkzeug | Потрібні порт0, start/close та зупинка з іншого потоку. На Windows стандартний SO_REUSEADDR дозволив повторний bind; приватний сервер усередині адаптера використовує ексклюзивний порт. https://werkzeug.palletsprojects.com/en/stable/serving/ |
| Java-сумісні пробіли | NBSP/U+2007/U+202F та U+0085 відрізняються від Python isspace. https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Character.html |

FastAPI, SQLAlchemy й окремий DI-фреймворк не потрібні для наявної поведінки. Статика розташована у pawnshop/public/; Flask віддає її без шаблонізації. JSON порівнюється за типами/значеннями, без несуттєвих відступів і порядку ключів. Прямі49 Java-відповідей отримано справжнім запуском еталона, а не сформовано вручну.
