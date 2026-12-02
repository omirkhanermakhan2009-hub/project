-- 01_reference.sql — справочные таблицы (владелец: друг).
-- Выполняется DatabaseManager при каждом старте ПЕРВЫМ, поэтому
-- везде IF NOT EXISTS / INSERT OR IGNORE: повторный запуск ничего не ломает.
-- Ссылок на таблицы лидера (teachers) здесь нет: они создаются позже в 02_people.sql,
-- поэтому curator_id и teacher_id — просто числа, а их существование проверяет сервис.

CREATE TABLE IF NOT EXISTS semesters (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    academic_year TEXT    NOT NULL,                       -- '2026-2027'
    number        INTEGER NOT NULL CHECK (number IN (1, 2)),
    start_date    TEXT    NOT NULL,                       -- ISO: '2026-09-01'
    end_date      TEXT    NOT NULL,
    is_current    INTEGER NOT NULL DEFAULT 0 CHECK (is_current IN (0, 1)),
    UNIQUE (academic_year, number),
    CHECK (end_date > start_date)                         -- ISO-даты сравниваются как строки
);

CREATE TABLE IF NOT EXISTS courses (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    code           TEXT    NOT NULL UNIQUE,
    name_kk        TEXT    NOT NULL,
    name_ru        TEXT    NOT NULL,
    credits        INTEGER NOT NULL CHECK (credits BETWEEN 1 AND 10),
    lecture_hours  INTEGER NOT NULL DEFAULT 0 CHECK (lecture_hours >= 0),
    practice_hours INTEGER NOT NULL DEFAULT 0 CHECK (practice_hours >= 0),
    lab_hours      INTEGER NOT NULL DEFAULT 0 CHECK (lab_hours >= 0),
    department     TEXT    NOT NULL
);

CREATE TABLE IF NOT EXISTS student_groups (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    code           TEXT    NOT NULL UNIQUE,
    specialty      TEXT    NOT NULL,
    admission_year INTEGER NOT NULL CHECK (admission_year >= 2000),
    curator_id     INTEGER                                -- id преподавателя, без FK (см. шапку)
);

CREATE TABLE IF NOT EXISTS rooms (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    number    TEXT    NOT NULL,
    building  TEXT    NOT NULL,
    capacity  INTEGER NOT NULL CHECK (capacity > 0),
    type      TEXT    NOT NULL CHECK (type IN ('LECTURE', 'COMPUTER', 'LAB')),
    equipment TEXT    NOT NULL DEFAULT '',
    UNIQUE (number, building)
);

CREATE TABLE IF NOT EXISTS time_slots (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    day_of_week INTEGER NOT NULL CHECK (day_of_week BETWEEN 1 AND 5),  -- 1 = понедельник (как DayOfWeek.getValue)
    pair_number INTEGER NOT NULL CHECK (pair_number BETWEEN 1 AND 6),
    start_time  TEXT    NOT NULL,                                     -- '08:00'
    end_time    TEXT    NOT NULL,
    UNIQUE (day_of_week, pair_number),
    CHECK (end_time > start_time)
);

CREATE TABLE IF NOT EXISTS course_assignments (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    course_id      INTEGER NOT NULL REFERENCES courses (id),
    group_id       INTEGER NOT NULL REFERENCES student_groups (id),
    teacher_id     INTEGER NOT NULL,                       -- без FK (см. шапку)
    semester_id    INTEGER NOT NULL REFERENCES semesters (id),
    lecture_pairs  INTEGER NOT NULL DEFAULT 0 CHECK (lecture_pairs >= 0),
    practice_pairs INTEGER NOT NULL DEFAULT 0 CHECK (practice_pairs >= 0),
    lab_pairs      INTEGER NOT NULL DEFAULT 0 CHECK (lab_pairs >= 0),
    UNIQUE (course_id, group_id, semester_id),
    CHECK (lecture_pairs + practice_pairs + lab_pairs > 0)
);

-- Сетка слотов: 5 дней × 6 пар по 90 минут, перерывы 10 минут, обед 50 минут после 3-й пары.
-- Время предварительное — уточнить у преподавателя.
INSERT OR IGNORE INTO time_slots (day_of_week, pair_number, start_time, end_time) VALUES
    (1, 1, '08:00', '09:30'), (1, 2, '09:40', '11:10'), (1, 3, '11:20', '12:50'),
    (1, 4, '13:40', '15:10'), (1, 5, '15:20', '16:50'), (1, 6, '17:00', '18:30'),
    (2, 1, '08:00', '09:30'), (2, 2, '09:40', '11:10'), (2, 3, '11:20', '12:50'),
    (2, 4, '13:40', '15:10'), (2, 5, '15:20', '16:50'), (2, 6, '17:00', '18:30'),
    (3, 1, '08:00', '09:30'), (3, 2, '09:40', '11:10'), (3, 3, '11:20', '12:50'),
    (3, 4, '13:40', '15:10'), (3, 5, '15:20', '16:50'), (3, 6, '17:00', '18:30'),
    (4, 1, '08:00', '09:30'), (4, 2, '09:40', '11:10'), (4, 3, '11:20', '12:50'),
    (4, 4, '13:40', '15:10'), (4, 5, '15:20', '16:50'), (4, 6, '17:00', '18:30'),
    (5, 1, '08:00', '09:30'), (5, 2, '09:40', '11:10'), (5, 3, '11:20', '12:50'),
    (5, 4, '13:40', '15:10'), (5, 5, '15:20', '16:50'), (5, 6, '17:00', '18:30');
