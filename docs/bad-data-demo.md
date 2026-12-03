# Демонстрация: как программа обрабатывает неверные данные (часть лидера)

Восемь случаев для защиты. Каждый воспроизводится вручную за минуту, и ни один не роняет программу.
Тексты сообщений проверяет тест [BadDataScenarioTest](../src/test/java/kz/ums/service/BadDataScenarioTest.java):
если код изменится, тест упадёт раньше, чем вы увидите расхождение на защите.

**Перед показом:** удалите `ums.db` и запустите `mvn javafx:run` — база создастся заново с демо-данными.
Демо-аккаунты: `admin / admin12345`, `teacher1 / teacher12345`, `student1 / student12345`.

## Восемь случаев

| № | Экран и что сделать | Что появится | Исключение | Бросается | Ловится и показывается |
| --- | --- | --- | --- | --- | --- |
| 1 | `admin` → Студенты → **Добавить**, поле «Фамилия» оставить пустым (или одни пробелы) → Сохранить | Поле «Фамилия» красное, под формой: «Фамилия не может быть пустой». Окно не закрывается | `IllegalArgumentException` | [Person.java:54](../src/main/java/kz/ums/model/Person.java#L54) | [StudentForm.java:156](../src/main/java/kz/ums/controller/StudentForm.java#L156) — подсветка поля и текст под формой |
| 2 | Та же форма, ИИН `06010150010` (11 цифр) | Поле ИИН красное: «ИИН должен состоять ровно из 12 цифр» | `IllegalArgumentException` | [Person.java:79](../src/main/java/kz/ums/model/Person.java#L79) | [StudentForm.java:156](../src/main/java/kz/ums/controller/StudentForm.java#L156) |
| 3 | Та же форма, все поля верные, ИИН `060101500101` (уже есть у студента Алиева) | Поле ИИН красное: «Человек с ИИН 060101500101 уже есть в системе» | `DuplicateIinException` (checked) | [StudentRepository.java:120](../src/main/java/kz/ums/repository/StudentRepository.java#L120) — нарушение UNIQUE в базе превращается в своё исключение | [StudentForm.java:127](../src/main/java/kz/ums/controller/StudentForm.java#L127) |
| 4 | Та же форма, в «Дата рождения» выбрать завтрашний день | Поле даты красное: «Дата рождения не может быть в будущем» | `IllegalArgumentException` | [Person.java:88](../src/main/java/kz/ums/model/Person.java#L88) | [StudentForm.java:156](../src/main/java/kz/ums/controller/StudentForm.java#L156) |
| 5 | `teacher1` → Ведомость оценок → Показать. Алиеву ввести экзамен `90`, Бековой — `101` → **Сохранить ведомость** | Красным под таблицей: «Балл «Экзамен» должен быть от 0 до 100, введено 101». Не сохранён **никто**, даже верный балл Алиева | `InvalidGradeException` (checked) | [GradeService.java:129](../src/main/java/kz/ums/service/GradeService.java#L129); вся ведомость проверяется до записи: [GradeService.java:60](../src/main/java/kz/ums/service/GradeService.java#L60) | [GradebookController.java:188](../src/main/java/kz/ums/controller/GradebookController.java#L188) |
| 6 | Студент пытается открыть чужие оценки | В интерфейсе такого пути **нет**: «Мои оценки» всегда берёт id вошедшего студента ([MyGradesController.java:78](../src/main/java/kz/ums/controller/MyGradesController.java#L78)). Если обойти экран, сервис отвечает «Можно смотреть только свои оценки» | `AccessDeniedException` (unchecked) | [GradeService.java:148](../src/main/java/kz/ums/service/GradeService.java#L148) | Показать тестом: `mvn test -Dtest=BadDataScenarioTest#case6_studentOpensSomeoneElsesGrades` |
| 7 | Экран входа: `admin` и неверный пароль **5 раз**, затем верный `admin12345` | 5 раз: «Неверный логин или пароль». Шестой раз, даже с верным паролем: «Слишком много неудачных попыток. Повторите вход через 5 минут» | `AuthenticationException` (checked) | [AuthService.java:81](../src/main/java/kz/ums/service/AuthService.java#L81) и [AuthService.java:61](../src/main/java/kz/ums/service/AuthService.java#L61) | [LoginController.java:43](../src/main/java/kz/ums/controller/LoginController.java#L43) — красный текст под полями, пароль стирается |
| 8 | `admin` → Студенты → **Импорт CSV** → файл [docs/demo/students-with-error.csv](demo/students-with-error.csv) | «Импортировано записей: 2. Ошибок: 1.», ниже список: «Строка 3: ИИН должен состоять ровно из 12 цифр». Две верные строки появились в таблице | `IllegalArgumentException` внутри строки → собирается в список, импорт **не прерывается** | [StudentService.java:196](../src/main/java/kz/ums/service/StudentService.java#L196) | [StudentsController.java:221](../src/main/java/kz/ums/controller/StudentsController.java#L221) — окно с результатом и списком ошибок |

> Внимание к случаю 7: блокировка действует 5 минут. Показывайте его **последним** или войдите после этого другим логином (`teacher1`).
> Перед вторым прогоном удалите `ums.db`, иначе в случае 8 студенты из CSV уже будут в базе и обе строки дадут «уже есть в системе».

## Запасной случай

| Экран и что сделать | Что появится | Исключение | Бросается | Ловится |
| --- | --- | --- | --- | --- |
| `admin` → Студенты → выбрать студента → **Сменить статус** → «Отчислен», причину не писать | «Для отчисления нужно указать причину», окно не закрывается. С причиной — сохраняется | `ValidationException` (checked) | [StudentService.java:234](../src/main/java/kz/ums/service/StudentService.java#L234) | [StudentsController.java:189](../src/main/java/kz/ums/controller/StudentsController.java#L189) |

## То же на казахском

Переключите ҚАЗ на экране входа или в меню — те же случаи дадут казахский текст, например:
«ЖСН дәл 12 цифрдан тұруы керек», «Логин немесе құпия сөз қате».
Это проверяет `BadDataScenarioTest.sameCasesInKazakh`.

## Что сказать преподавателю (30 секунд)

> «Неверные данные останавливаются в трёх местах. Модель не даёт создать объект с плохим ИИН или датой — сеттер бросает исключение.
> База ловит то, что видно только ей, — повтор ИИН, — и репозиторий превращает это в наше `DuplicateIinException`.
> Сервис проверяет правила: балл от 0 до 100, права, причина отчисления. Контроллер ничего не проверяет сам,
> он только ловит исключение и показывает текст пользователю — поэтому программа не падает, а окно остаётся открытым для исправления.»

## Чего здесь нет

- Не цифра в ведомости (например, `abc`) превращается в балл `-1` и отклоняется с текстом «…введено -1». Работает, но сообщение не идеальное; лучше было бы «введите число». Это можно улучшить в `GradebookController.SCORE_CONVERTER`.
- Случаи модуля второго участника (курсы, аудитории, конфликты расписания) — в его сценарии.
