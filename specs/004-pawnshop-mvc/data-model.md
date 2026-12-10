# Модель даних 004

## CollateralItem
id: незмінний первинний ключ, чутливий до регістру, непорожній, без пробілів/роздільників шляху. description: непорожній рядок, український текст і спеціальні символи зберігаються. appraisedValue: BigDecimal >0, точність до двох десяткових знаків; у БД — точний TEXT. Необроблений вхід може містити сирий рядок оцінки, він не зберігається як окрема колонка.

## LoanAgreement
Договір має колекцію 0..* CollateralItem. На вебетапі один робочий контекст WEB-1, стан Draft, навчальний позичальник. Колекція є знімком усіх записів чинної таблиці; окремі договори/зв’язки не додаються до схеми. Предметні фінансові методи й основна item класичного конструктора зберігаються; новий порожній вебконтекст не ініціює фінансових дій.

## SQLite
Єдина чинна таблиця collateral_items(id TEXT NOT NULL PRIMARY KEY COLLATE BINARY, description TEXT NOT NULL, appraised_value TEXT NOT NULL). Ідентична схемі003, без міграцій. target/pawnshop.db; новий файл спочатку порожній. Модель читає SQLite, а не покладається на застарілий кеш.

## OperationResult
success, FailureReason(VALIDATION/NOT_FOUND/FORBIDDEN/STORAGE_ERROR), українське message, список CollateralItem. Немає HTTP-коду. ApiResponse належить view та має status/body. У JSON оцінка рядком, щоб не втрачати копійки в JavaScript.
