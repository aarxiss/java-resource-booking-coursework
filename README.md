# Система бронювання навчальних ресурсів

Курсовий проєкт з дисципліни «Конструювання програмного забезпечення JAVA».
Java 21, Maven, SQLite JDBC, JUnit 5. CLI для бронювання аудиторій і лабораторій з перевіркою конфліктів та транзакційним аудитом.

## Матеріали для перевірки

- [Звіт українською — 8 сторінок](report/zvit.pdf)
- [Відеодемонстрація — MP4, 49 секунд, без звуку](demo/walkthrough.mp4)
- [Сім скриншотів](report/screenshots)
- [Готовий виконуваний JAR](artifacts/resource-booking.jar)
- [Вихідний код](src/main/java/org/coursework/booking)
- [Тести](src/test/java/org/coursework/booking)
- [Лог збірки](demo/build.log), [результати JUnit](test-results), [лог сценаріїв](demo/scenarios.log)

Якщо GitHub не відтворює MP4 або PDF, відкрийте файл і натисніть Download raw file.

## Запуск

Потрібен JDK 21. Для готового JAR Maven не потрібен.

```sh
java -jar artifacts/resource-booking.jar help
java -jar artifacts/resource-booking.jar --db booking.db resources
java -jar artifacts/resource-booking.jar --db booking.db book room-a Olena 2026-12-08T10:00 2026-12-08T11:00 6
java -jar artifacts/resource-booking.jar --db booking.db bookings
java -jar artifacts/resource-booking.jar --db booking.db audit
```

Для скасування: `java -jar artifacts/resource-booking.jar --db booking.db cancel UUID`, де UUID повертає команда book. Ім'я з пробілами беріть у лапки. Файл БД створюється автоматично; його батьківський каталог має існувати. Повторне бронювання того самого інтервалу поверне конфлікт.

## Збірка і тести

```sh
mvn -B clean verify
java -jar target/resource-booking.jar help
```

Перевірено на Windows 11, Temurin 21.0.13.1 та Maven 3.9.11: **34 тести, 0 помилок, 0 пропусків**. Перша збірка потребує мережі для завантаження залежностей. Звіти від збереженого запуску лежать у test-results; повторний запуск створює target/surefire-reports.

## Правила та архітектура

- room-a: 8 місць, максимум 4 години; lab-a: 4 місця, максимум 2 години.
- Понеділок–п'ятниця, 08:00–20:00, подія в межах однієї дати.
- Місцевий час закладу, точність до хвилини, роки 0001–9999.
- Інтервали [start, end): 10:00–11:00 та 11:00–12:00 сумісні.
- Скасування зберігає історію та звільняє інтервал. Повторне скасування відхиляється.
- Main відповідає за CLI; BookingService — за валідацію; BookingRepository — за контракт сховища; SqliteBookingRepository — за SQL і транзакції.
- Патерни: Repository, Strategy, Simple Factory.

BEGIN IMMEDIATE бере блокування запису до перевірки перетину. Перевірка, бронювання й аудит виконуються в одній транзакції. За помилки виконується ROLLBACK. Тести охоплюють конкурентні заявки та навмисний збій аудиту під час створення й скасування.

## Повторний запис демонстрації

У Windows з JDK 21, Maven та ffmpeg у PATH:

```powershell
powershell -ExecutionPolicy Bypass -File demo/record.ps1
```

Скрипт перебудовує проєкт і виконує реальні CLI-команди в окремих JVM. Swing-вікно показує їхній вивід, кадри кодуються у MP4. Під час запису не закривайте й не переміщуйте вікно. Скрипт створює нову демонстраційну БД; звіт PDF автоматично не оновлюється.

## Межі реалізації

Локальний навчальний CLI для одного закладу. Немає авторизації, ролей, повторюваних подій і редагування довідника. Минулі дати дозволені для відтворюваних прикладів. Прямий запис у SQLite поза застосунком може обійти сервісну валідацію. Аудит фіксує успішні зміни; відхилені запити видно у логах CLI.
