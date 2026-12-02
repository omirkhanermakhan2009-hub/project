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

## Экраны

| | |
| --- | --- |
| ![Вход](docs/screenshots/01-login.png) | ![Студенты](docs/screenshots/02-admin-students.png) |
| ![Ведомость](docs/screenshots/04-teacher-gradebook.png) | ![Мои оценки](docs/screenshots/05-student-mygrades.png) |

Скриншоты пересоздаются командой `mvn test -Dtest=ScreenshotsTest -Dums.screenshots=docs/screenshots`.

## Сценарий показа (5 минут)

1. Вход `admin`: «Студенты» — поиск «тыбал» или «ИС», сортировка по GPA по убыванию.
2. «Добавить»: ввести ИИН из 11 цифр — поле подсветится, окно не закроется. Затем ИИН существующего студента — «уже есть в системе».
3. «Сменить статус» → «Отчислен» без причины — отказ; с причиной — сохранено.
4. Переключить RU / ҚАЗ — интерфейс переводится сразу.
5. Выйти, вход `teacher1`: «Ведомость оценок» → «Показать». Ввести экзамен 90 — итог и буква посчитаются сами; ввести 101 и «Сохранить» — отказ, ничего не записано.
6. Выйти, вход `student1`: «Мои оценки» — GPA накопительный и по семестрам, «Экспорт CSV».
7. Пять раз неверный пароль — вход блокируется на 5 минут.

Разделы «Курсы», «Группы», «Аудитории», «Расписание», «Отчёты» — модуль второго участника, пока заглушки.

## UML

Исходники PlantUML и готовые картинки лежат в `docs/uml/`:

- [Пакеты и слои](docs/uml/packages.png)
- [Люди и вход — модель](docs/uml/people-model.png)
- [Люди и вход — репозитории и сервисы](docs/uml/people-services.png)
- [Оценки и GPA](docs/uml/grades.png)
- [Экраны JavaFX](docs/uml/ui.png)

Перерисовать: `java -jar plantuml.jar -charset UTF-8 -tpng docs/uml/*.puml` (Graphviz не нужен).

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
