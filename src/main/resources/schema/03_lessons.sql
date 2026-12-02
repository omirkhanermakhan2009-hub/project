-- 03_lessons.sql — занятия расписания (владелец: друг).
-- Выполняется последним: ссылается на таблицы из 01_reference.sql и на teachers из 02_people.sql.
-- Одна таблица на все виды занятий, вид — в колонке type. По ней LessonRepository
-- создаёт нужный подкласс (LectureLesson, PracticeLesson, LabLesson).

CREATE TABLE IF NOT EXISTS lessons (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    type         TEXT    NOT NULL CHECK (type IN ('LECTURE', 'PRACTICE', 'LAB')),
    course_id    INTEGER NOT NULL REFERENCES courses (id),
    teacher_id   INTEGER NOT NULL REFERENCES teachers (id),
    group_id     INTEGER NOT NULL REFERENCES student_groups (id),
    room_id      INTEGER NOT NULL REFERENCES rooms (id),
    time_slot_id INTEGER NOT NULL REFERENCES time_slots (id),
    week_parity  TEXT    NOT NULL DEFAULT 'ALL' CHECK (week_parity IN ('ALL', 'ODD', 'EVEN')),
    semester_id  INTEGER NOT NULL REFERENCES semesters (id),
    -- Жёсткая страховка: аудитория, преподаватель и группа не могут дважды стоять в одном
    -- слоте с ОДИНАКОВОЙ чётностью. Пересечение ALL с ODD или EVEN база не видит,
    -- поэтому главная проверка — ConflictChecker в коде (задача 3Г).
    UNIQUE (semester_id, room_id, time_slot_id, week_parity),
    UNIQUE (semester_id, teacher_id, time_slot_id, week_parity),
    UNIQUE (semester_id, group_id, time_slot_id, week_parity)
);

-- Индексы под частые выборки: расписание группы, преподавателя, аудитории
CREATE INDEX IF NOT EXISTS idx_lessons_group ON lessons (group_id, semester_id);
CREATE INDEX IF NOT EXISTS idx_lessons_teacher ON lessons (teacher_id, semester_id);
CREATE INDEX IF NOT EXISTS idx_lessons_room ON lessons (room_id, semester_id);
