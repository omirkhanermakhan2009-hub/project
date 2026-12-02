# Карта OOP для защиты (часть лидера: люди, вход, оценки, экраны)

Каждая ссылка открывает строку кода. В IDE: `Ctrl+N` → имя класса, затем `Ctrl+G` → номер строки.
Фраза для защиты рассчитана на 30 секунд, её надо сказать своими словами, не читая.

## 1. Четыре принципа

| Принцип | Класс и строка | Что показать | Фраза для защиты |
| --- | --- | --- | --- |
| **Инкапсуляция** | [Person.java:16](../src/main/java/kz/ums/model/Person.java#L16), [Person.java:76](../src/main/java/kz/ums/model/Person.java#L76) | Поле `iin` приватное, записать его можно только через `setIin`, а сеттер бросает `IllegalArgumentException`, если не 12 цифр | «Снаружи нельзя положить в объект неверный ИИН: поле закрыто, а единственный вход — сеттер с проверкой. Поэтому любой `Student` в программе всегда корректный» |
| **Инкапсуляция** | [DatabaseManager.java:30](../src/main/java/kz/ums/database/DatabaseManager.java#L30), [AuthService.java:35](../src/main/java/kz/ums/service/AuthService.java#L35) | Приватный конструктор + фабрики `fromConfig()` / `forUrl()`; счётчики неудачных входов — приватные `Map` внутри `AuthService` | «Как устроена блокировка входа, знает только `AuthService`. Снаружи есть один метод `login`, сбросить счётчик в обход нельзя» |
| **Наследование** | [Person.java:11](../src/main/java/kz/ums/model/Person.java#L11), [Student.java:11](../src/main/java/kz/ums/model/Student.java#L11) | `BaseEntity` → `Person` → `Student`, `Teacher`, `Administrator`. ФИО, ИИН, e-mail и их проверки написаны один раз в `Person` | «Общие поля людей и проверки лежат в одном месте; `Student` добавляет только своё — группу и статус» |
| **Наследование** | [AbstractJdbcRepository.java:24](../src/main/java/kz/ums/repository/AbstractJdbcRepository.java#L24) | Все репозитории наследуют открытие соединения, `PreparedStatement` и `try-with-resources` | «Код работы с JDBC написан один раз; наследник пишет только свой SQL и метод `map`» |
| **Полиморфизм** | [PersonModelTest.java:55](../src/test/java/kz/ums/model/PersonModelTest.java#L55), [Student.java:35](../src/main/java/kz/ums/model/Student.java#L35), [Teacher.java:28](../src/main/java/kz/ums/model/Teacher.java#L28) | Один цикл `for (Person p : people)` вызывает `describe()` и `getRole()`, а Java сама выбирает версию студента, преподавателя или админа | «Цикл не знает, кто перед ним. Метод выбирается во время выполнения по настоящему типу объекта — это позднее связывание» |
| **Полиморфизм** | [StudentService.java:38](../src/main/java/kz/ums/service/StudentService.java#L38), [GradeService.java:26](../src/main/java/kz/ums/service/GradeService.java#L26) | Модуль друга получает `StudentProvider` и `GradeProvider`, а работает с `StudentService` и `GradeService`; в тестах вместо них подставляются заглушки | «Друг зависит от интерфейса, а не от класса. Поэтому в тесте я подставляю заглушку, и его код не меняется» |
| **Абстракция** | [Person.java:32](../src/main/java/kz/ums/model/Person.java#L32) | `abstract Role getRole()` и `abstract String describe()`: «просто человека» создать нельзя | «Person задаёт, *что* умеет любой человек, а *как* — решает подкласс» |
| **Абстракция** | [AbstractJdbcRepository.java:42](../src/main/java/kz/ums/repository/AbstractJdbcRepository.java#L42), [Repository.java:13](../src/main/java/kz/ums/interfaces/Repository.java#L13) | `abstract T map(ResultSet)`: сервис вызывает `findById` и не знает про SQL и таблицы | «Сервис говорит “найди студента”, а как это делается в базе, от него спрятано» |

## 2. Абстрактные классы

| Класс | Абстрактные методы | Зачем |
| --- | --- | --- |
| [BaseEntity](../src/main/java/kz/ums/model/BaseEntity.java#L6) | — | Общий `id` и `equals`/`hashCode` по id ([строка 20](../src/main/java/kz/ums/model/BaseEntity.java#L20)). Создавать его самого бессмысленно |
| [Person](../src/main/java/kz/ums/model/Person.java#L11) | `getRole()`, `describe()` | Общее для всех людей, роль и описание у каждого свои |
| [AbstractJdbcRepository](../src/main/java/kz/ums/repository/AbstractJdbcRepository.java#L24) | `tableName()`, `map(ResultSet)` | Шаблон работы с JDBC для всех таблиц |

## 3. Интерфейсы (у меня их больше двух)

| Интерфейс | Кто реализует | Зачем |
| --- | --- | --- |
| [Repository<T, ID>](../src/main/java/kz/ums/interfaces/Repository.java#L13) | все репозитории | Единый CRUD: `save`, `findById`, `findAll`, `update`, `delete` |
| [Authenticatable](../src/main/java/kz/ums/interfaces/Authenticatable.java#L6) | [User](../src/main/java/kz/ums/model/User.java#L7) | «Может войти в систему»: `checkPassword`, `getRole` |
| [Gradable](../src/main/java/kz/ums/interfaces/Gradable.java#L9) | [Student](../src/main/java/kz/ums/model/Student.java#L11) | «Есть оценки и GPA». GPA берётся у `GradeProvider`, формулы в `Student` нет |
| `StudentProvider`, `TeacherProvider`, `GradeProvider` | `StudentService`, `TeacherService`, `GradeService` | Контракт между моим модулем и модулем друга |
| `PasswordHasher` | `Pbkdf2PasswordHasher` | Алгоритм хэша можно заменить, не трогая `User` и `AuthService` |

## 4. Коллекции

| Тип | Где | Зачем именно эта коллекция |
| --- | --- | --- |
| `List` | [StudentService.java:151](../src/main/java/kz/ums/service/StudentService.java#L151) | Результаты поиска; сортировка возвращает **новый** список, исходный не меняется |
| `Set` (HashSet) | [StudentService.java:173](../src/main/java/kz/ums/service/StudentService.java#L173) | Занятые ИИН при импорте CSV: `contains` работает мгновенно, дубликаты невозможны по смыслу |
| `Set` (EnumSet) | [AccessPolicy.java:19](../src/main/java/kz/ums/service/AccessPolicy.java#L19) | Набор прав роли |
| `Map` (EnumMap) | [AccessPolicy.java:19](../src/main/java/kz/ums/service/AccessPolicy.java#L19) | Роль → её права. Ключ — enum, поэтому EnumMap |
| `Map` (HashMap) | [AuthService.java:35](../src/main/java/kz/ums/service/AuthService.java#L35), [StudentService.java:144](../src/main/java/kz/ums/service/StudentService.java#L144) | Логин → число неудач; id студента → GPA (считаем один раз, а не при каждом сравнении) |
| `Map` (TreeMap) | [GradeCalculator.java:25](../src/main/java/kz/ums/service/GradeCalculator.java#L25), [строка 71](../src/main/java/kz/ums/service/GradeCalculator.java#L71) | Шкала оценок по нижней границе. `floorEntry(94)` сразу даёт строку «90–94 → A-» без перебора |
| `Map` (LinkedHashMap) | [GradeService.java:100](../src/main/java/kz/ums/service/GradeService.java#L100) | Выписка «семестр → оценки»: сохраняет порядок семестров |

## 5. Свои исключения: где бросаются и где ловятся

| Исключение | Тип | Бросается | Ловится и показывается |
| --- | --- | --- | --- |
| `UmsException` | checked, базовое | — | — |
| `DuplicateIinException` | checked | [StudentRepository.java:119](../src/main/java/kz/ums/repository/StudentRepository.java#L119) (UNIQUE в базе), [StudentService.java:189](../src/main/java/kz/ums/service/StudentService.java#L189) (импорт) | [StudentForm.java:127](../src/main/java/kz/ums/controller/StudentForm.java#L127): подсвечивает поле ИИН; [StudentService.java:194](../src/main/java/kz/ums/service/StudentService.java#L194): ошибка строки CSV |
| `ValidationException` | checked | [StudentService.java:227](../src/main/java/kz/ums/service/StudentService.java#L227) (возраст < 15, отчисление без причины) | [StudentsController.java:189](../src/main/java/kz/ums/controller/StudentsController.java#L189): текст в окне смены статуса |
| `AuthenticationException` | checked | [AuthService.java:57](../src/main/java/kz/ums/service/AuthService.java#L57) (блокировка), [строка 77](../src/main/java/kz/ums/service/AuthService.java#L77) (неверные данные) | `LoginController.onLogin`: красный текст под полями |
| `InvalidGradeException` | checked | [GradeService.java:127](../src/main/java/kz/ums/service/GradeService.java#L127) (балл не 0–100) | `GradebookController.onSave`: сообщение под ведомостью, ничего не сохранено |
| `AccessDeniedException` | unchecked | [AccessPolicy.java:59](../src/main/java/kz/ums/service/AccessPolicy.java#L59), [GradeService.java:146](../src/main/java/kz/ums/service/GradeService.java#L146) | Экраны и так скрывают недоступные кнопки; если всё же случилось — `Dialogs.messageOf` |
| `DataAccessException` | unchecked | `AbstractJdbcRepository` — обёртка над `SQLException` | Откат транзакции в [GradeRepository.java:80](../src/main/java/kz/ums/repository/GradeRepository.java#L80), затем сообщение на экране |

**Почему одни checked, другие unchecked.** Checked — ошибки, которые пользователь может исправить (повторный ИИН, неверный балл, не тот пароль): компилятор заставляет их обработать. Unchecked — ошибки программы или базы (`AccessDeniedException`, `DataAccessException`): исправить их «на месте» нельзя, ловим в одном месте наверху.

## 6. Ещё пять вещей, о которых спросят

| Вопрос | Где | Ответ в одну фразу |
| --- | --- | --- |
| Почему `BigDecimal`, а не `double`? | [GpaCalculator.java:41](../src/main/java/kz/ums/service/GpaCalculator.java#L41), [строка 76](../src/main/java/kz/ums/service/GpaCalculator.java#L76) | `double` хранит 0.1 неточно; GPA 3.335 должен округлиться до 3.34, это гарантирует только `BigDecimal` с `HALF_UP` |
| Зачем `PreparedStatement`? | [StudentRepository.java:65](../src/main/java/kz/ums/repository/StudentRepository.java#L65) | Значение передаётся отдельно от текста SQL, поэтому SQL-инъекция невозможна |
| Зачем `try-with-resources`? | [AbstractJdbcRepository.java:64](../src/main/java/kz/ums/repository/AbstractJdbcRepository.java#L64) | Соединение и запрос закрываются сами, даже если вылетело исключение |
| Что такое транзакция у вас? | [GradeRepository.java:72](../src/main/java/kz/ums/repository/GradeRepository.java#L72) | Ведомость пишется целиком: при ошибке `rollback`, не сохраняется ни одна оценка |
| Что такое синглтон и где? | [SessionContext.java:9](../src/main/java/kz/ums/service/SessionContext.java#L9), [строка 13](../src/main/java/kz/ums/service/SessionContext.java#L13) | Один объект на всю программу (приватный конструктор): кто сейчас вошёл, видят все экраны |
