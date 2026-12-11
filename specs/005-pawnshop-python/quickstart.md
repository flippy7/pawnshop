# Швидка перевірка005

Python3.14, PowerShell, корінь репозиторію:
```powershell
py -3.14 -m venv .venv-python
.venv-python/Scripts/python -m pip install -r requirements-dev.txt
.venv-python/Scripts/python -m pytest -q
.venv-python/Scripts/python -m pawnshop
```

Відкрийте http://localhost:8080/. Додайте, змініть і видаліть запис, перевірте відмову дублю. Для перевірки збереження додайте річ, зупиніть Ctrl+C і перезапустіть без видалення data/. Порт8080 має бути вільним. Тести використовують тимчасові каталоги й не потребують Java або наявної робочої БД. Контракт і R1–R6 — як у004.

Знімки сторінки мають показувати адресний рядок. Повні журнали зберігаються в logs/. Фінальний скрін IDE converge та компактний Word ведуться окремим report-checklist.md.
