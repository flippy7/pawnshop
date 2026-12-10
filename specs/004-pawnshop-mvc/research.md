# Дослідження рішень

## Javalin та залежності
Рішення: io.javalin:javalin:6.7.0, com.fasterxml.jackson.core:jackson-databind:2.18.3, org.slf4j:slf4j-simple:2.0.17. Версії підтверджені [parent POM](https://repo.maven.apache.org/maven2/io/javalin/javalin-parent/6.7.0/javalin-parent-6.7.0.pom). API відповідає методичці; нові config.routes приклади Javalin7 не змішуються з6.
Точні start/port/stop: [Javalin.java](https://github.com/javalin/javalin/blob/javalin-parent-6.7.0/javalin/src/main/java/io/javalin/Javalin.java). JSON mapper: [JavalinJackson](https://github.com/javalin/javalin/blob/javalin-parent-6.7.0/javalin/src/main/java/io/javalin/json/JavalinJackson.kt). Статика: [StaticFilesConfig](https://github.com/javalin/javalin/blob/javalin-parent-6.7.0/javalin/src/main/java/io/javalin/config/StaticFilesConfig.kt).
Альтернатива Javalin7 має інший API маршрутів, Spring/ORM зайві. JSON/фреймворк імпортує тільки один адаптер. Тести використовують стандартний HttpClient.

## Домен і початковий стан
Користувач погодив список речей замість одиночної композиції, чернетку WEB-1/навчального позичальника, офіційний стиль та власний CSS. Для порожньої чернетки @Inject потребує тільки storage, бо початкові дані задає Main після getInstance. Фінансовий конструктор/методи залишаються доступними; немає фіктивної заставної речі або демонстраційного наповнення.

## Валідація та транзакції
Не переносити правила в контролер при перехопленні помилок валідуючого конструктора: контролер передає необроблений CollateralItem, модель створює валідну сутність. Вставка лише INSERT. Читання знімка дозволене всередині транзакції, публікація колекції — після commit. Спільну Connection захищає одна синхронізована модель. Не використовувати optimistic UI, який показує дані до відповіді сервера.

## Стиль і бібліотеки
Власний CSS погоджений розробником; немає залежності від CDN. Заголовки із зарубками, синьо-сірий колір, чітка сітка, червона дія видалення, різні блоки успіху/відмови. JavaScript лише додає класи стану й не задає CSS-властивостей.
