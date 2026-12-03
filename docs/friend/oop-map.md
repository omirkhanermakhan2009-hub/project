# Карта OOP для защиты (часть второго участника: справочники, расписание, отчёты, экраны)

Каждая ссылка открывает строку кода. В IDE: `Ctrl+N` → имя класса, затем `Ctrl+G` → номер строки.
Фраза для защиты рассчитана на 30 секунд, её надо сказать своими словами, не читая.
Часть лидера (люди, вход, оценки) — в [docs/oop-map.md](../oop-map.md). Диаграммы — в [docs/uml](../uml).

## 1. Четыре принципа

| Принцип | Класс и строка | Что показать | Фраза для защиты |
| --- | --- | --- | --- |
| **Инкапсуляция** | [Course.java:11](../../src/main/java/kz/ums/model/Course.java#L11), [Course.java:65](../../src/main/java/kz/ums/model/Course.java#L65) | Все поля приватные; конструктор сам вызывает сеттеры, а `setCredits` бросает `IllegalArgumentException`, если кредитов не 1–10 | «Неверный курс нельзя даже создать: конструктор идёт через те же сеттеры с проверками. Объект `Course` в программе всегда корректный» |
| **Инкапсуляция** | [ScheduleConflictException.java:18](../../src/main/java/kz/ums/exception/ScheduleConflictException.java#L18), [CourseStatsReport.java:110](../../src/main/java/kz/ums/report/CourseStatsReport.java#L110) | Список конфликтов хранится как `List.copyOf` — только чтение; распределение оценок отдаётся копией | «Снаружи можно посмотреть список, но нельзя его испортить: я отдаю копию, а не своё поле» |
| **Наследование** | [Lesson.java:11](../../src/main/java/kz/ums/model/Lesson.java#L11), [LectureLesson.java:4](../../src/main/java/kz/ums/model/LectureLesson.java#L4) | `BaseEntity` → `Lesson` → `LectureLesson`, `PracticeLesson`, `LabLesson`. Курс, группа, аудитория, слот, чётность и их проверки написаны один раз в `Lesson` | «Подкласс занятия — это 20 строк: только свой вид и своё правило аудитории. Всё общее — в родителе» |
| **Наследование** | [Report.java:29](../../src/main/java/kz/ums/report/Report.java#L29), [AbstractReferenceRepository.java:18](../../src/main/java/kz/ums/repository/AbstractReferenceRepository.java#L18), [RoomCapacityException.java:12](../../src/main/java/kz/ums/exception/RoomCapacityException.java#L12) | Пять отчётов наследуют `Report`; репозитории справочников — `AbstractReferenceRepository` (а он — `AbstractJdbcRepository` лидера); `RoomCapacityException` — частный случай `ScheduleConflictException` | «Экспорт в CSV/TXT написан один раз в `Report`, а каждый отчёт даёт только заголовки и строки» |
| **Полиморфизм** | [Lesson.java:61](../../src/main/java/kz/ums/model/Lesson.java#L61), [ConflictChecker.java:66](../../src/main/java/kz/ums/service/ConflictChecker.java#L66), [LectureLesson.java:17](../../src/main/java/kz/ums/model/LectureLesson.java#L17), [LabLesson.java:17](../../src/main/java/kz/ums/model/LabLesson.java#L17) | `ConflictChecker` вызывает `candidate.isRoomSuitable(room, size)` и не знает вида занятия; лекция, практика и лабораторная отвечают по-своему | «В проверке конфликтов нет ни одного `if (лекция)`. Java сама вызывает версию нужного подкласса — это позднее связывание» |
| **Полиморфизм** | [Report.java:64](../../src/main/java/kz/ums/report/Report.java#L64), [ScheduleController.java:263](../../src/main/java/kz/ums/controller/ScheduleController.java#L263) | Шаблонный метод `generate()` вызывает абстрактные `headers()` и `rows()`; экран красит карточку по `getType()` | «`generate()` один на все отчёты, а таблица у каждого своя. Экран строит колонки из `headers()` и не знает, какой отчёт перед ним» |
| **Абстракция** | [Schedulable.java:11](../../src/main/java/kz/ums/interfaces/Schedulable.java#L11), [Schedulable.java:29](../../src/main/java/kz/ums/interfaces/Schedulable.java#L29) | Интерфейс «можно поставить в расписание»: слот, аудитория, преподаватель, группа, чётность и `default overlaps()` | «Проверке пересечения не важно, что это за класс, — важно, что у него есть время и неделя» |
| **Абстракция** | [Lesson.java:54](../../src/main/java/kz/ums/model/Lesson.java#L54), [Report.java:48](../../src/main/java/kz/ums/report/Report.java#L48), [AbstractReferenceRepository.java:29](../../src/main/java/kz/ums/repository/AbstractReferenceRepository.java#L29) | `abstract getType()`, `abstract headers()/rows()`, `abstract countReferences()`: «просто занятие» или «просто отчёт» создать нельзя | «Родитель говорит, *что* должно быть, а *как* — решает подкласс» |

## 2. Абстрактные классы

| Класс | Абстрактные методы | Зачем |
| --- | --- | --- |
| [Lesson](../../src/main/java/kz/ums/model/Lesson.java#L11) | `getType()`, `isRoomSuitable(room, size)` | Общие поля и проверки занятия. Объект создаётся фабрикой [Lesson.create](../../src/main/java/kz/ums/model/Lesson.java#L41) по виду занятия; ею же пользуется репозиторий при чтении из базы ([LessonRepository.java:132](../../src/main/java/kz/ums/repository/LessonRepository.java#L132)) |
| [Report](../../src/main/java/kz/ums/report/Report.java#L29) | `headers()`, `rows()` | Шаблон отчёта: `final generate()`, общий `footer()`, `chartData()`, экспорт CSV и TXT |
| [AbstractReferenceRepository](../../src/main/java/kz/ums/repository/AbstractReferenceRepository.java#L18) | `countReferences(id)` | Сколько записей ссылается на курс / группу / аудиторию / семестр — сервис проверяет это перед удалением |

## 3. Интерфейсы

| Интерфейс | Кто реализует | Зачем |
| --- | --- | --- |
| [Schedulable](../../src/main/java/kz/ums/interfaces/Schedulable.java#L11) | [Lesson](../../src/main/java/kz/ums/model/Lesson.java#L11) и все его подклассы | «Стоит в расписании»: время, аудитория, люди и `default overlaps()` — одна реализация для всех |
| [Exportable](../../src/main/java/kz/ums/interfaces/Exportable.java#L8) | [Report](../../src/main/java/kz/ums/report/Report.java#L29) и пять отчётов | «Можно выгрузить в файл»: `exportCsv`, `exportTxt` |
| `CourseProvider`, `GroupProvider`, `SemesterProvider` | [CourseService](../../src/main/java/kz/ums/service/CourseService.java#L29), [GroupService](../../src/main/java/kz/ums/service/GroupService.java#L21), [SemesterService](../../src/main/java/kz/ums/service/SemesterService.java#L17) | Контракт с модулем лидера: оценки и экраны лидера берут курсы и семестры через интерфейс, а не через мой класс |
| `StudentProvider`, `TeacherProvider`, `GradeProvider` (лидера) | используются в [ConflictChecker](../../src/main/java/kz/ums/service/ConflictChecker.java#L24), `ScheduleService`, `ReportService` | Я считаю размер группы и GPA, не зная, как лидер их хранит; в тестах подставляю заглушки |

## 4. Коллекции

| Тип | Где | Зачем именно эта коллекция |
| --- | --- | --- |
| `List` | [ConflictChecker.java:40](../../src/main/java/kz/ums/service/ConflictChecker.java#L40) | Проверка возвращает **все** конфликты сразу, а не первый — пользователь видит полный список |
| `Map` (HashMap) | [ConflictChecker.java:91](../../src/main/java/kz/ums/service/ConflictChecker.java#L91) | «Слот → занятия в нём»: при проверке смотрим одну корзину, а не всё расписание |
| `Map` (TreeMap) | [ScheduleService.java:182](../../src/main/java/kz/ums/service/ScheduleService.java#L182), [GpaRatingReport.java:70](../../src/main/java/kz/ums/report/GpaRatingReport.java#L70) | «День недели → занятия» и «группа → средний GPA»: ключи сами идут по порядку (понедельник первым, группы по алфавиту) |
| `Map` (LinkedHashMap) | [CourseStatsReport.java:91](../../src/main/java/kz/ums/report/CourseStatsReport.java#L91) | Распределение букв A, A-, B+…: порядок вставки сохраняется — так и рисуется график |
| `Set` (HashSet) | [CourseService.java:160](../../src/main/java/kz/ums/service/CourseService.java#L160), [ReportService.java:213](../../src/main/java/kz/ums/service/ReportService.java#L213) | Занятые коды курсов при импорте (`add` вернёт `false` на повторе); группы преподавателя для проверки прав (`contains` мгновенно) |
| `Set` (TreeSet) | [ScheduleController.java:161](../../src/main/java/kz/ums/controller/ScheduleController.java#L161) | Дни и номера пар для сетки: без повторов и сразу по порядку |
| `Comparator` | [CourseService.java:123](../../src/main/java/kz/ums/service/CourseService.java#L123), [ScheduleService.java:36](../../src/main/java/kz/ums/service/ScheduleService.java#L36) | Сортировка по выбранному полю; названия — через `Collator`, чтобы кириллица шла по алфавиту |

## 5. Свои исключения: где бросаются и где ловятся

| Исключение | Тип | Бросается | Ловится и показывается |
| --- | --- | --- | --- |
| `DuplicateCodeException` | checked | [CourseRepository.java:95](../../src/main/java/kz/ums/repository/CourseRepository.java#L95), [GroupRepository.java:92](../../src/main/java/kz/ums/repository/GroupRepository.java#L92) — нарушение UNIQUE в базе | [CoursesController.java:158](../../src/main/java/kz/ums/controller/CoursesController.java#L158), [GroupsController.java:209](../../src/main/java/kz/ums/controller/GroupsController.java#L209): поле «Код» красное |
| `EntityInUseException` | checked | [CourseService.java:96](../../src/main/java/kz/ums/service/CourseService.java#L96), [GroupService.java:70](../../src/main/java/kz/ums/service/GroupService.java#L70) — на запись ещё ссылаются | [CoursesController.java:106](../../src/main/java/kz/ums/controller/CoursesController.java#L106), [GroupsController.java:127](../../src/main/java/kz/ums/controller/GroupsController.java#L127): окно ошибки, запись осталась |
| `ScheduleConflictException` | checked, внутри список `Conflict` | [ScheduleService.java:100](../../src/main/java/kz/ums/service/ScheduleService.java#L100) | [ScheduleController.java:331](../../src/main/java/kz/ums/controller/ScheduleController.java#L331): красная ячейка; [FormDialog.java:148](../../src/main/java/kz/ums/controller/FormDialog.java#L148): список под формой |
| `RoomCapacityException` | checked, наследник предыдущего | [ScheduleService.java:97](../../src/main/java/kz/ums/service/ScheduleService.java#L97) — единственная проблема: группа не помещается | там же: ловится как `ScheduleConflictException` (полиморфизм в `catch`) |
| `ReportExportException` | checked | [Report.java:103](../../src/main/java/kz/ums/report/Report.java#L103) — обёртка над `IOException` с именем файла | [ReportsController.java:256](../../src/main/java/kz/ums/controller/ReportsController.java#L256): окно ошибки |
| `IllegalArgumentException` | unchecked, стандартное | сеттеры модели: [Course.java:40](../../src/main/java/kz/ums/model/Course.java#L40), [Room.java:50](../../src/main/java/kz/ums/model/Room.java#L50), [Semester.java:30](../../src/main/java/kz/ums/model/Semester.java#L30) | [FormDialog.java:97](../../src/main/java/kz/ums/controller/FormDialog.java#L97): подсвечивает именно то поле, чей сеттер отказал |

**Почему checked.** Занятая аудитория, повтор кода, удаление используемой группы — обычные ситуации, которые пользователь исправит сам. Компилятор заставляет экран их обработать, поэтому программа не падает.

## 6. Ещё пять вещей, о которых спросят

| Вопрос | Где | Ответ в одну фразу |
| --- | --- | --- |
| Как вы находите пересечение ODD и ALL? | [WeekParity.java:27](../../src/main/java/kz/ums/model/WeekParity.java#L27), [Schedulable.java:29](../../src/main/java/kz/ums/interfaces/Schedulable.java#L29) | «Каждую неделю» пересекается с любой чётностью, нечётная с чётной — нет; `overlaps` = тот же слот **и** общие недели |
| Что такое шаблонный метод? | [Report.java:64](../../src/main/java/kz/ums/report/Report.java#L64) | `generate()` — `final`: порядок шагов одинаковый, а шаги (`headers`, `rows`) подставляет подкласс |
| Что такое фабрика и где? | [Lesson.java:41](../../src/main/java/kz/ums/model/Lesson.java#L41) | `Lesson.create(type, …)` по виду выбирает подкласс; экран и репозиторий не пишут `new LectureLesson` |
| Почему проверка удаления в сервисе, а не в базе? | [AbstractReferenceRepository.java:29](../../src/main/java/kz/ums/repository/AbstractReferenceRepository.java#L29), [GroupService.java:66](../../src/main/java/kz/ums/service/GroupService.java#L66) | База тоже не даст удалить (внешний ключ), но сообщение было бы техническим; сервис сначала считает ссылки и говорит понятно |
| Почему `BigDecimal` в отчётах? | [Report.java:165](../../src/main/java/kz/ums/report/Report.java#L165), [CourseStatsReport.java:70](../../src/main/java/kz/ums/report/CourseStatsReport.java#L70) | Средний балл и GPA округляются `HALF_UP` до двух знаков точно, `double` дал бы 3.3349999 |
