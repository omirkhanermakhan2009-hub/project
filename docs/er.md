# ER-диаграмма UMS

Схема описана миграцией `ums-server/src/main/resources/db/migration/V1__init.sql`.
Связи показаны по внешним ключам; поля опущены для краткости.

```mermaid
erDiagram
    FACULTY ||--o{ DEPARTMENT : "has"
    FACULTY ||--o{ SPECIALTY : "has"
    DEPARTMENT ||--o{ TEACHER : "employs"
    USER |o--o| TEACHER : "1:1 (optional)"
    USER |o--o| STUDENT : "1:1 (optional)"
    USER |o--o{ AUDIT_LOG : "writes"
    SPECIALTY ||--o{ STUDENT : "has"
    SPECIALTY ||--o{ STUDENT_GROUP : "has"
    SPECIALTY ||--o{ CURRICULUM_ITEM : "plans"
    COURSE ||--o{ CURRICULUM_ITEM : "included in"
    STUDENT_GROUP |o--o{ STUDENT : "contains"
    COURSE ||--o{ COURSE_OFFERING : "offered as"
    STUDENT_GROUP ||--o{ COURSE_OFFERING : "studies"
    TEACHER ||--o{ COURSE_OFFERING : "teaches"
    SEMESTER ||--o{ COURSE_OFFERING : "in"
    STUDENT ||--o{ GRADE : "has"
    COURSE_OFFERING ||--o{ GRADE : "for"
    COURSE_OFFERING ||--o{ LESSON : "scheduled as"
    ROOM ||--o{ LESSON : "hosts"
    TIME_SLOT ||--o{ LESSON : "at"
    TEACHER ||--o{ LESSON : "leads"
    STUDENT_GROUP ||--o{ LESSON : "attends"
    LESSON ||--o{ ATTENDANCE : "recorded in"
    STUDENT ||--o{ ATTENDANCE : "has"
```

## Ключевые ограничения

| Таблица | Ограничение | Что защищает |
| --- | --- | --- |
| `users` | `login` UNIQUE | дубликаты логинов |
| `students` | `student_no` UNIQUE, `iin` UNIQUE | дубликаты номера и ИИН |
| `grades` | UNIQUE (`student_id`, `offering_id`) | одна оценка на студента и пән |
| `course_offerings` | UNIQUE (`course_id`, `group_id`, `semester_id`) | дубликат пәна у группы |
| `lessons` | UNIQUE (`room_id`, `timeslot_id`, `week_parity`) и аналогичные для `teacher_id` и `group_id` | одинаковый слот у аудитории, преподавателя или группы |

## Ограничение UNIQUE на `lessons` не полное

UNIQUE с `week_parity` не ловит пересечение `ALL` и `ODD` (или `ALL` и `EVEN`): это разные значения ключа.
Такие конфликты проверяет `ConflictChecker` на этапе 5а, а при гонке двух запросов нарушение UNIQUE превращается в ответ 409.

## Денормализация в `lessons`

Поля `teacher_id` и `group_id` дублируют значения из `course_offerings`. Без этого нельзя поставить UNIQUE на преподавателя и группу.
Синхронность держит сервис: занятие создаётся только с преподавателем и группой из своего пәна.
