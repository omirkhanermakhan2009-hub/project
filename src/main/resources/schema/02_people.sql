-- Таблицы людей, входа и оценок (владелец: лидер).
-- Ссылки на student_groups, courses, semesters описаны в 01_reference.sql (владелец: друг).

CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    login         TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    salt          TEXT NOT NULL,
    role          TEXT NOT NULL CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT')),
    person_id     INTEGER
);

CREATE TABLE IF NOT EXISTS students (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    last_name   TEXT NOT NULL,
    first_name  TEXT NOT NULL,
    middle_name TEXT,
    iin         TEXT NOT NULL UNIQUE,
    birth_date  TEXT,
    email       TEXT,
    phone       TEXT,
    group_id    INTEGER REFERENCES student_groups(id),
    status      TEXT NOT NULL DEFAULT 'ACTIVE'
                CHECK (status IN ('ACTIVE', 'ACADEMIC_LEAVE', 'EXPELLED', 'GRADUATED')),
    status_reason TEXT,
    enrolled_on TEXT
);

CREATE TABLE IF NOT EXISTS teachers (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    last_name    TEXT NOT NULL,
    first_name   TEXT NOT NULL,
    middle_name  TEXT,
    iin          TEXT NOT NULL UNIQUE,
    birth_date   TEXT,
    email        TEXT,
    phone        TEXT,
    department   TEXT,
    position     TEXT,
    degree       TEXT,
    weekly_hours INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS administrators (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    last_name   TEXT NOT NULL,
    first_name  TEXT NOT NULL,
    middle_name TEXT,
    iin         TEXT NOT NULL UNIQUE,
    birth_date  TEXT,
    email       TEXT,
    phone       TEXT,
    office_name TEXT
);

CREATE TABLE IF NOT EXISTS grades (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id  INTEGER NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    course_id   INTEGER NOT NULL REFERENCES courses(id),
    semester_id INTEGER NOT NULL REFERENCES semesters(id),
    rk1         INTEGER CHECK (rk1  BETWEEN 0 AND 100),
    rk2         INTEGER CHECK (rk2  BETWEEN 0 AND 100),
    exam        INTEGER CHECK (exam BETWEEN 0 AND 100),
    UNIQUE (student_id, course_id, semester_id)
);

CREATE TABLE IF NOT EXISTS grade_scale (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    min_score INTEGER NOT NULL,
    max_score INTEGER NOT NULL,
    letter    TEXT NOT NULL UNIQUE,
    points    REAL NOT NULL
);

-- Начальная шкала (INSERT OR IGNORE: повторный запуск ничего не дублирует)
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (95, 100, 'A',  4.00);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (90, 94,  'A-', 3.67);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (85, 89,  'B+', 3.33);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (80, 84,  'B',  3.00);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (75, 79,  'B-', 2.67);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (70, 74,  'C+', 2.33);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (65, 69,  'C',  2.00);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (60, 64,  'C-', 1.67);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (55, 59,  'D+', 1.33);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (50, 54,  'D',  1.00);
INSERT OR IGNORE INTO grade_scale (min_score, max_score, letter, points) VALUES (0,  49,  'F',  0.00);
