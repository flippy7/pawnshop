# HTTP-контракт005

Успадковано004/contracts/api.md та фактичний Java-код без нових маршрутів.

| Метод | Шлях | Успіх |
| --- | --- | --- |
| GET | /api/pawnshop | 200, success/items/message |
| POST | /api/pawnshop | 201, success/message |
| PUT | /api/pawnshop/{id} | 200, success/message |
| DELETE | /api/pawnshop/{id} | 200, success/message |

Item: id, description, appraisedValue (точний текст із двома знаками у відповіді). VALIDATION400, NOT_FOUND404, FORBIDDEN409, STORAGE_ERROR500. Українські повідомлення беруться з legacy LoanAgreement.

Неправильне/порожнє JSON-тіло, null, масив або складний тип відомого поля передається як порожній вхід; unknown-поля ігноруються. Числа й bool відтворюють Jackson String-coercion. GET зі збоєм повертає500, а не успішний порожній список. ID тіла PUT збігається з ID шляху. Після зміни браузер повторює GET. Статичні файли копіюються побайтово.

Реальні HTTP-тести порівнюють49 відповідей Java, включно з українськими повідомленнями, Unicode, точністю, дублями та JSON-крайовими випадками. Окремо перевіряються409/500, зайнятий порт і перезапуск.
