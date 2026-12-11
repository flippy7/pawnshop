# Модель даних005

Джерело —004/data-model.md та код legacy-java/. Класи, зв’язки й поля не додаються.

LoanAgreement має основну item для збережених фінансових методів і collateral_items для вебконтексту WEB-1. Стани Draft, Ready, Active, Rejected, Redeemed незмінні. CollateralItem містить id, description, appraised_value (Decimal) та submitted_value для сирого вводу. Сховище оголошене ABC з тими самими операціями у snake_case. OperationResult/ApiResponse — dataclass, FailureReason — Enum.

SQLite collateral_items(id,description,appraised_value) зберігає ті самі TEXT-поля й BINARY PRIMARY KEY. Decimal форматується з двома знаками без округлення; у JSON поле appraisedValue лишається текстовим. date дає той самий ISO-формат. Порожня WEB-1 не створює фіктивної речі. Методи фінансового конструктора перевіряються окремо від вебCRUD.
