# UMS — информационная система управления университетом

Настольное приложение на Java 21: JavaFX, чистый JDBC, SQLite, JUnit 5. Без Spring и ORM.

## Запуск

Нужны JDK 21 и Maven.

```powershell
mvn javafx:run   # открывает окно «UMS»
mvn test         # тесты
```

Файл базы `ums.db` создаётся рядом с программой. Адрес базы задаётся в `config.properties` (по умолчанию SQLite).

## Демо-аккаунты

Создаются при первом запуске. Данные вымышленные, только для демонстрации.

| Логин | Пароль | Роль |
| --- | --- | --- |
| admin | admin12345 | ADMIN |
| teacher1 | teacher12345 | TEACHER |
| student1 | student12345 | STUDENT |

## Структура

```
src/main/java/kz/ums/
├── model/        сущности
├── view/         ViewManager, общие компоненты JavaFX
├── controller/   контроллеры экранов
├── service/      бизнес-правила
├── repository/   доступ к таблицам (единственное место с SQL)
├── database/     DatabaseManager, загрузка схем
├── exception/    свои исключения
├── interfaces/   Repository, *Provider и другие контракты
├── util/         валидаторы, хэш пароля
└── Main.java
src/main/resources/
├── view/         FXML
└── schema/       SQL-схемы: 01_reference.sql, 02_people.sql, 03_lessons.sql
```

## Правила работы в Git

- В `main` напрямую не пушим: ветка `feature/<модуль>-<задача>` и pull request, который читает второй.
- Коммиты маленькие, со своего аккаунта: `grades: add GpaCalculator with tests`.
- Файлы и таблицы имеют одного владельца: схемы `01` и `03` у друга, `02` у лидера.
- Между модулями общаемся только через интерфейсы `*Provider` из пакета `interfaces`.
