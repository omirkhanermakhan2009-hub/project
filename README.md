# UMS — информационная система управления университетом

Настольное приложение на Java 21: JavaFX, чистый JDBC, SQLite, JUnit 5. Без Spring, Hibernate и ORM.
Модули: студенты и преподаватели, вход и роли, оценки и GPA, справочники (курсы, группы, аудитории, семестры), расписание.

## Запуск за 5 минут

1. Установите **JDK 21** и **Maven 3.9+** (проверка: `java -version` и `mvn -v`).
2. Склонируйте репозиторий и запустите:

```powershell
git clone https://github.com/omirkhanermakhan2009-hub/project.git
```

```powershell
cd project
```

```powershell
mvn javafx:run
```

При первом запуске рядом с программой создаётся файл базы `ums.db` с таблицами и демо-данными. Чтобы начать с чистой базы, удалите `ums.db`.
Адрес базы задаётся в `config.properties` (по умолчанию SQLite; для MySQL — строка `jdbc:mysql://…` и драйвер в `pom.xml`).

Тесты:

```powershell
mvn test
```

Всего **163 теста** в 24 тестовых классах (один из них — `ScreenshotsTest`, генератор скриншотов: он запускается только вручную). Тест экранов `UiSmokeTest` без монитора (например, на сервере CI) пропускается сам.

## Демо-аккаунты

Данные вымышленные, только для демонстрации.

| Логин | Пароль | Роль | Что видит |
| --- | --- | --- | --- |
| admin | admin12345 | ADMIN | всё: студенты, преподаватели, ведомость, справочники, расписание, отчёты |
| teacher1 | teacher12345 | TEACHER | студенты (только просмотр), ведомость оценок, расписание, отчёты |
| student1 | student12345 | STUDENT | свои оценки и GPA, расписание |

## Требования преподавателя → где в проекте

Ссылки ведут на файл и строку. Л — лидер, Д — второй участник.

| № | Требование | Где в проекте | Кто |
| --- | --- | --- | --- |
| 1 | Язык Java | Java 21, Maven: [pom.xml](pom.xml) | оба |
| 2 | Не меньше 10 классов | 108 классов в [src/main/java/kz/ums](src/main/java/kz/ums) | оба |
| 3 | Encapsulation | Приватные поля и сеттеры с проверкой: [Person.setIin](src/main/java/kz/ums/model/Person.java#L76), [Room](src/main/java/kz/ums/model/Room.java), [TimeSlot](src/main/java/kz/ums/model/TimeSlot.java); приватный конструктор [DatabaseManager](src/main/java/kz/ums/database/DatabaseManager.java#L30) | оба |
| 4 | Inheritance | Л: [BaseEntity](src/main/java/kz/ums/model/BaseEntity.java) → [Person](src/main/java/kz/ums/model/Person.java) → [Student](src/main/java/kz/ums/model/Student.java), [Teacher](src/main/java/kz/ums/model/Teacher.java), [Administrator](src/main/java/kz/ums/model/Administrator.java). Д: [Lesson](src/main/java/kz/ums/model/Lesson.java) → [LectureLesson](src/main/java/kz/ums/model/LectureLesson.java), [PracticeLesson](src/main/java/kz/ums/model/PracticeLesson.java), [LabLesson](src/main/java/kz/ums/model/LabLesson.java); [Report](src/main/java/kz/ums/report/Report.java) → пять отчётов в [report](src/main/java/kz/ums/report). Репозитории: [AbstractJdbcRepository](src/main/java/kz/ums/repository/AbstractJdbcRepository.java) → все `*Repository` | оба |
| 5 | Polymorphism | Л: `describe()` и `getRole()` у разных людей в одном цикле [PersonModelTest:55](src/test/java/kz/ums/model/PersonModelTest.java#L55). Д: `isRoomSuitable()` у трёх типов занятий [Lesson:61](src/main/java/kz/ums/model/Lesson.java#L61); пять отчётов в одном цикле `for (Report report : reports)` [ReportsTest:288](src/test/java/kz/ums/report/ReportsTest.java#L288) | оба |
| 6 | Abstract class | Л: [Person](src/main/java/kz/ums/model/Person.java#L11), [BaseEntity](src/main/java/kz/ums/model/BaseEntity.java#L6), [AbstractJdbcRepository](src/main/java/kz/ums/repository/AbstractJdbcRepository.java#L24). Д: [Lesson](src/main/java/kz/ums/model/Lesson.java), [AbstractReferenceRepository](src/main/java/kz/ums/repository/AbstractReferenceRepository.java), [Report](src/main/java/kz/ums/report/Report.java#L29) с шаблонным методом [generate()](src/main/java/kz/ums/report/Report.java#L64) | оба |
| 7 | Не меньше 2 interface | Л: [Repository](src/main/java/kz/ums/interfaces/Repository.java), [Authenticatable](src/main/java/kz/ums/interfaces/Authenticatable.java), [Gradable](src/main/java/kz/ums/interfaces/Gradable.java), [PasswordHasher](src/main/java/kz/ums/util/PasswordHasher.java). Д: [Schedulable](src/main/java/kz/ums/interfaces/Schedulable.java), [Exportable](src/main/java/kz/ums/interfaces/Exportable.java). Контракты между модулями: `StudentProvider`, `TeacherProvider`, `GradeProvider`, `CourseProvider`, `GroupProvider`, `SemesterProvider` в [interfaces](src/main/java/kz/ums/interfaces) | оба |
| 8 | Collections: List, Map, Set | **List** — результаты поиска и сортировки [StudentService:151](src/main/java/kz/ums/service/StudentService.java#L151). **Map** — права ролей `EnumMap` [AccessPolicy:19](src/main/java/kz/ums/service/AccessPolicy.java#L19), шкала оценок `TreeMap` [GradeCalculator:25](src/main/java/kz/ums/service/GradeCalculator.java#L25), занятия по слотам [ConflictChecker:43](src/main/java/kz/ums/service/ConflictChecker.java#L43), расписание по дням `TreeMap` [ScheduleService:183](src/main/java/kz/ums/service/ScheduleService.java#L183), буквы курса `LinkedHashMap` [CourseStatsReport:88](src/main/java/kz/ums/report/CourseStatsReport.java#L88). **Set** — занятые ИИН при импорте [StudentService:173](src/main/java/kz/ums/service/StudentService.java#L173), коды курсов при импорте [CourseService:160](src/main/java/kz/ums/service/CourseService.java#L160), группы преподавателя для отчётов [ReportService:212](src/main/java/kz/ums/service/ReportService.java#L212) | оба |
| 9 | Свои исключения | Базовое [UmsException](src/main/java/kz/ums/exception/UmsException.java). Л: `DuplicateIinException`, `ValidationException`, `AuthenticationException`, `InvalidGradeException`, `AccessDeniedException`, `DataAccessException`. Д: `ScheduleConflictException`, `RoomCapacityException`, `EntityInUseException`, `DuplicateCodeException`, `ReportExportException`. Все в [exception](src/main/java/kz/ums/exception). Где бросаются и ловятся — [docs/oop-map.md](docs/oop-map.md#5-свои-исключения-где-бросаются-и-где-ловятся) | оба |
| 10 | JDBC (MySQL или SQLite) | SQLite через `sqlite-jdbc`; `PreparedStatement` и `try-with-resources` в [AbstractJdbcRepository](src/main/java/kz/ums/repository/AbstractJdbcRepository.java#L64); транзакция с `rollback` [GradeRepository.saveAll](src/main/java/kz/ums/repository/GradeRepository.java#L70); схемы в [schema](src/main/resources/schema) | оба |
| 11 | GUI (JavaFX) | FXML в [resources/view](src/main/resources/view), контроллеры в [controller](src/main/java/kz/ums/controller), стиль [app.css](src/main/resources/css/app.css), тексты на русском и казахском в [i18n](src/main/resources/i18n). Л: вход, меню, студенты, преподаватели, ведомость, мои оценки. Д: экраны справочников и расписания — в работе | Л, Д |
| 12 | CRUD | Л: студенты [StudentService](src/main/java/kz/ums/service/StudentService.java), преподаватели [TeacherService](src/main/java/kz/ums/service/TeacherService.java), оценки [GradeService](src/main/java/kz/ums/service/GradeService.java). Д: курсы [CourseService](src/main/java/kz/ums/service/CourseService.java), группы [GroupService](src/main/java/kz/ums/service/GroupService.java), аудитории [RoomService](src/main/java/kz/ums/service/RoomService.java), занятия [ScheduleService](src/main/java/kz/ums/service/ScheduleService.java) | оба |
| 13 | Авторизация, не меньше 2 ролей | 3 роли: ADMIN, TEACHER, STUDENT. Вход и блокировка после 5 попыток [AuthService](src/main/java/kz/ums/service/AuthService.java), права ролей [AccessPolicy](src/main/java/kz/ums/service/AccessPolicy.java), хэш PBKDF2 [Pbkdf2PasswordHasher](src/main/java/kz/ums/util/Pbkdf2PasswordHasher.java), меню по роли [ShellController](src/main/java/kz/ums/controller/ShellController.java) | Л |
| 14 | Поиск и сортировка | Л: студенты по ФИО и ИИН [StudentRepository.search](src/main/java/kz/ums/repository/StudentRepository.java), сортировка по фамилии, ИИН, группе, GPA [StudentService.sortBy](src/main/java/kz/ums/service/StudentService.java#L136). Д: курсы [CourseService.search](src/main/java/kz/ums/service/CourseService.java#L104) и [sort](src/main/java/kz/ums/service/CourseService.java#L122), группы [GroupService.search](src/main/java/kz/ums/service/GroupService.java#L76), занятия [ScheduleService.search](src/main/java/kz/ums/service/ScheduleService.java#L152) и [sort](src/main/java/kz/ums/service/ScheduleService.java#L166), аудитории [RoomService.filter](src/main/java/kz/ums/service/RoomService.java#L62) | оба |
| 15 | Не меньше 5 JUnit-тестов | 163 теста в [src/test/java](src/test/java): у лидера 72, у второго участника 91 | оба |
| 16 | UML Class Diagram | [docs/uml](docs/uml): пакеты, люди и вход, оценки, экраны лидера; справочники, расписание, отчёты, экраны второго участника (PNG и исходники PlantUML) | Л, Д |
| 17 | Git/GitHub | Ветки `feature/…` на каждую задачу, pull request [#1](https://github.com/omirkhanermakhan2009-hub/project/pull/1) и [#2](https://github.com/omirkhanermakhan2009-hub/project/pull/2), коммиты каждого участника со своего аккаунта; история: `git log --oneline --graph` | оба |
| 18 | Архитектура (слои) | Пакеты `model`, `view`, `controller`, `service`, `repository`, `database`, `exception`, `interfaces`, `util`. SQL только в `repository`, контроллеры вызывают только `service`. Схема слоёв: [packages.png](docs/uml/packages.png) | оба |

Подробная карта OOP с фразами для защиты: [docs/oop-map.md](docs/oop-map.md) (лидер), [docs/friend/oop-map.md](docs/friend/oop-map.md) (второй участник).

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

Разделы «Курсы», «Группы», «Аудитории», «Расписание», «Отчёты» в меню уже есть; их экраны делает второй участник, сервисы для них готовы.

## Формулы (как договорились, уточняются у преподавателя)

- Итог по курсу = 0,3·РК1 + 0,3·РК2 + 0,4·Экзамен (веса в `config.properties`).
- Допуск к экзамену: средневзвешенное РК1 и РК2 не ниже 50.
- Шкала: A 95–100 = 4.00 … F 0–49 = 0 (таблица `grade_scale`).
- GPA = Σ(баллы по шкале × кредиты) / Σ кредиты, `BigDecimal`, округление HALF_UP до 2 знаков.

## UML

Исходники PlantUML и картинки лежат в `docs/uml/`:

- [Пакеты и слои](docs/uml/packages.png)
- [Люди и вход — модель](docs/uml/people-model.png)
- [Люди и вход — репозитории и сервисы](docs/uml/people-services.png)
- [Оценки и GPA](docs/uml/grades.png)
- [Экраны JavaFX](docs/uml/ui.png)
- [Справочники — курсы, группы, аудитории, семестры](docs/uml/reference-model.png)
- [Расписание — занятия и конфликты](docs/uml/schedule.png)
- [Отчёты](docs/uml/reports.png)
- [Экраны JavaFX второго участника](docs/uml/friend-ui.png)

Перерисовать: `java -jar plantuml.jar -charset UTF-8 -tpng docs/uml/*.puml` (Graphviz не нужен).

## Структура

```
src/main/java/kz/ums/
├── model/        сущности: Person, Student, Teacher, Course, Lesson …
├── view/         ViewManager, Async, Dialogs
├── controller/   контроллеры экранов JavaFX
├── service/      бизнес-правила: GPA, права, конфликты расписания
├── repository/   доступ к таблицам (единственное место с SQL)
├── database/     DatabaseManager, демо-данные
├── exception/    свои исключения
├── interfaces/   Repository, Gradable, Schedulable, *Provider
├── util/         проверки, хэш пароля, переводы, CSV
├── AppContext.java   сборка сервисов
└── Main.java
src/main/resources/
├── view/         FXML
├── css/          стиль
├── i18n/         тексты kk и ru
└── schema/       SQL: 01_reference.sql (Д), 02_people.sql (Л), 03_lessons.sql (Д)
```

## Кто что делал

| Участник | Модули |
| --- | --- |
| Лидер | каркас проекта, люди и роли, вход и права, репозитории людей и оценок, сервисы студентов и преподавателей, оценки и GPA, экраны входа, студентов, преподавателей, ведомости и «Мои оценки», UML, карта OOP |
| Второй участник | справочники (курсы, группы, аудитории, семестры, сетка пар), занятия и их иерархия, проверка конфликтов, сервис расписания; в работе — экраны справочников и расписания, отчёты |

## Правила работы в Git

- В `main` напрямую не пушим: ветка `feature/<модуль>-<задача>` и pull request, который читает второй.
- Коммиты маленькие, со своего аккаунта: `grades: add GpaCalculator with tests`.
- Файлы и таблицы имеют одного владельца: схемы `01` и `03` у второго участника, `02` у лидера.
- Между модулями общаемся только через интерфейсы `*Provider` из пакета `interfaces`.
