# CRC-картки Python-версії005

| Клас | Обов’язки | Співвиконавці |
| --- | --- | --- |
| PawnshopParticipant | Ідентифікація й роль | Borrower, Appraiser, Cashier |
| Borrower | Подати річ, ініціювати викуп/продовження | CollateralItem, Cashier |
| Appraiser | Оцінити річ | CollateralItem, ICollateralAppraisal |
| Cashier | Координувати фінансові дії й повідомлення | LoanAgreement, ICollateralAppraisal |
| StolenItemCheckService | Локальна перевірка викрадення | CollateralItem, IStolenItemCheck |
| CollateralItem | Дані речі й точна оцінка | LoanAgreement, Appraiser |
| LoanAgreement | Фінансові стани, CRUD та R1–R6 | Borrower, CollateralItem, ICollateralItemStorage |
| ICollateralItemStorage | Контракт збереження й читання | LoanAgreement, SqliteCollateralItemStorage |
| ICollateralAppraisal | Контракт оцінювання | Appraiser, Cashier |
| IStolenItemCheck | Контракт перевірки | StolenItemCheckService, LoanAgreement |
| OperationResult | Предметний результат без HTTP | FailureReason, LoanAgreement, PawnshopWebView |
| FailureReason | Категорія предметної відмови | OperationResult |
| PawnshopController | Делегування моделі й вигляду | LoanAgreement, PawnshopWebView |
| PawnshopWebView | DTO та коди HTTP | OperationResult, ApiResponse |
| ApiResponse | Підготовлена відповідь | PawnshopWebView, FlaskWebServer |
| SqliteCollateralItemStorage | SQL, схема й транзакції | ICollateralItemStorage, sqlite3.Connection |
| WebServer | Контракт запуску й зупинки | FlaskWebServer |
| FlaskWebServer | HTTP/JSON/статика та lifecycle | PawnshopController, WebServer |
| PawnshopModule | Зв’язати реалізації й володіти ресурсами | LoanAgreement, SqliteCollateralItemStorage, FlaskWebServer |

Зміни проти Java: ті самі предметні обов’язки; Flask-адаптер і ручний корінь композиції замінили Javalin/Guice. Дати/суми — date/Decimal; методи snake_case. Історичні crc.xlsx та usecase.puml не змінюються.
