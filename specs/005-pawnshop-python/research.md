# Дослідження005
Окремийдослідницькийагентпідтвердивпервиннимиджерелами:
- Flask3.1.3,Python>=3.9:https://pypi.org/pypi/Flask/json; https://flask.palletsprojects.com/en/stable/installation/.
- pytest9.2.0,Python>=3.10:https://pypi.org/pypi/pytest/json;https://docs.pytest.org/en/stable/getting-started.html.
- SQLite:явнийtransactioncontrol,isolation_level=None,check_same_thread=False+RLock:https://docs.python.org/3.14/library/sqlite3.html.
- Decimalcontext28недостатнійдляBigDecimal:localcontextдинамічноїточності,trapInexact:https://docs.python.org/3.14/library/decimal.html.
- Werkzeugmake_server.startbindможевикидатиSystemExit;shutdownвіншомупотоці:https://werkzeug.palletsprojects.com/en/stable/serving/.
- Flaskget_jsonможедати415;Javaочікує400відмоделі. Використатиrawbody/json.loads,весьJSONлишеадаптер:https://flask.palletsprojects.com/en/stable/api/.
- UnicodeJavaisBlank/IDнееквівалентніPythonisspace:NBSP/U+2007/U+202FіU+0085:https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Character.html.
Альтернативи:FastAPIпотребуєзайвогодекларативноговалідатора,SQLAlchemy/DIфреймворкзайві. ВласнастатикауFlaskstatic_folder=../public,route/віддаєindex.htmlбезшаблонізації. ТочнепорівнянняJSONнепотребуєпорядкуключів/відступів,алезначеннярядківітипиповиннізбігатися.
