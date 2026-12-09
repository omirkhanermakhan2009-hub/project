package kz.ums.database;

import kz.ums.exception.DataAccessException;
import kz.ums.exception.UmsException;
import kz.ums.model.Grade;
import kz.ums.model.Role;
import kz.ums.model.Student;
import kz.ums.model.Teacher;
import kz.ums.model.User;
import kz.ums.repository.GradeRepository;
import kz.ums.repository.StudentRepository;
import kz.ums.repository.TeacherRepository;
import kz.ums.repository.UserRepository;
import kz.ums.util.PasswordHasher;
import kz.ums.util.Pbkdf2PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Демо-данные для показа: пользователи admin, teacher1, student1, группа, три курса, три семестра,
 * несколько студентов с оценками. Всё вымышленное. Повторный запуск ничего не дублирует
 * и не перетирает оценки, которые уже поменяли в программе. Пароли для демонстрации перечислены в README.
 */
public class DemoDataLoader {

    /** Справочные строки (таблицы модуля справочников). INSERT OR IGNORE: если строка с этим id есть, она не трогается. */
    private static final String[] REFERENCE_ROWS = {
            "INSERT OR IGNORE INTO semesters (id, academic_year, number, start_date, end_date, is_current) VALUES "
                    + "(1, '2025-2026', 1, '2025-09-01', '2025-12-31', 0), "
                    + "(2, '2025-2026', 2, '2026-01-15', '2026-05-31', 0), "
                    + "(3, '2026-2027', 1, '2026-09-01', '2026-12-31', 1)",
            "INSERT OR IGNORE INTO courses (id, code, name_kk, name_ru, credits, lecture_hours, practice_hours, lab_hours, department) VALUES "
                    + "(1, 'CS101', 'Бағдарламалау негіздері', 'Основы программирования', 5, 30, 15, 30, 'Информатика'), "
                    + "(2, 'MA101', 'Математикалық талдау', 'Математический анализ', 6, 30, 30, 0, 'Математика'), "
                    + "(3, 'EN101', 'Ағылшын тілі', 'Английский язык', 3, 0, 45, 0, 'Языки')",
            "INSERT OR IGNORE INTO student_groups (id, code, specialty, admission_year) VALUES "
                    + "(1, 'ИС-24', 'Информационные системы', 2024), "
                    + "(2, 'ВТ-24', 'Вычислительная техника', 2024)"
    };

    /** Вымышленные студенты группы ИС-24: фамилия, имя, отчество, ИИН. */
    private static final String[][] STUDENTS = {
            {"Алиев", "Нурлан", "Ержанович", "060101500101"},
            {"Бекова", "Айгерим", "Сериковна", "060215600102"},
            {"Ким", "Даниил", "Олегович", "060322500103"},
            {"Сабитова", "Дана", "Маратовна", "060407600104"},
            {"Токтаров", "Ерлан", "Асетович", "060519500105"}
    };

    private final DatabaseManager db;
    private final UserRepository users;
    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final GradeRepository grades;
    private final PasswordHasher hasher;

    public DemoDataLoader(DatabaseManager db, PasswordHasher hasher) {
        this.db = db;
        this.users = new UserRepository(db, hasher);
        this.teachers = new TeacherRepository(db);
        this.students = new StudentRepository(db);
        this.grades = new GradeRepository(db);
        this.hasher = hasher;
    }

    public void load() throws UmsException {
        boolean referenceReady = loadReferenceRows();

        if (users.findByLogin("admin").isEmpty()) {
            addUser("admin", "admin12345", Role.ADMIN, null);
        }
        if (users.findByLogin("teacher1").isEmpty()) {
            Teacher t = new Teacher("Демо", "Преподаватель", null, "Информатика");
            t.setIin("900101000011");
            t.setPosition("старший преподаватель");
            t.setWeeklyHours(18);   // ставка нужна отчёту о нагрузке, иначе там «ставка не указана»
            teachers.save(t);
            addUser("teacher1", "teacher12345", Role.TEACHER, t.getId());
        }
        addTeacherIfMissing("Сатыбалдиев", "Аскар", "Нурланович", "780312300021", "Информатика", "доцент", 18);
        addTeacherIfMissing("Нурпеисова", "Гульнара", "Ахметовна", "820605400022", "Математика", "профессор", 12);
        if (referenceReady) {
            addCourseAssignments();
        }

        Long groupId = referenceReady ? 1L : null;
        if (users.findByLogin("student1").isEmpty()) {
            Student s = new Student("Демо", "Студент", null, "050101000022", groupId);
            students.save(s);
            addUser("student1", "student12345", Role.STUDENT, s.getId());
            if (referenceReady) {
                addDemoGrades(s.getId(), 0);
            }
        }
        for (int i = 0; i < STUDENTS.length; i++) {
            String[] d = STUDENTS[i];
            if (students.findByIin(d[3]).isEmpty()) {
                Student s = new Student(d[0], d[1], d[2], d[3], groupId);
                students.save(s);
                if (referenceReady) {
                    addDemoGrades(s.getId(), i + 1);
                }
            }
        }
    }

    /**
     * Справочные таблицы создаёт 01_reference.sql другого модуля. Если их ещё нет, демо-оценки
     * не создаются (оценки ссылаются на курсы и семестры), а остальные демо-данные загружаются.
     */
    private boolean loadReferenceRows() {
        try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
            for (String sql : REFERENCE_ROWS) {
                st.execute(sql);
            }
            return true;
        } catch (DataAccessException | SQLException e) {
            return false;
        }
    }

    /**
     * Нагрузка преподавателей в текущем семестре (2026-2027 / 1) — нужна для отчёта о нагрузке.
     * Преподавателя находим по ИИН, курс и группу — по коду, семестр — по году и номеру.
     * Строки: {код курса, код группы, ИИН преподавателя, лекции, практики, лабораторные}.
     */
    private void addCourseAssignments() {
        Object[][] rows = {
                {"CS101", "ИС-24", "780312300021", 1, 1, 1},   // Сатыбалдиев (Информатика)
                {"MA101", "ИС-24", "820605400022", 1, 1, 0},   // Нурпеисова (Математика)
                {"EN101", "ВТ-24", "900101000011", 0, 2, 0}    // teacher1 (демо)
        };
        // Курс, группу и семестр ищем по коду, а не по id: если под id 1–3 лежат другие записи,
        // нагрузка не привяжется к чужому курсу. Если демо-курса или группы нет, SELECT ничего не вернёт
        // и строка просто не вставится. id нагрузки выдаёт база; повтор не даст UNIQUE (курс, группа, семестр).
        String sql = "INSERT OR IGNORE INTO course_assignments (course_id, group_id, teacher_id, semester_id, "
                + "lecture_pairs, practice_pairs, lab_pairs) "
                + "SELECT c.id, g.id, ?, s.id, ?, ?, ? FROM courses c, student_groups g, semesters s "
                + "WHERE c.code = ? AND g.code = ? AND s.academic_year = '2026-2027' AND s.number = 1";
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (Object[] r : rows) {
                Long teacherId = teachers.findByIin((String) r[2]).map(Teacher::getId).orElse(null);
                if (teacherId == null) {
                    continue;   // преподавателя удалили — эту нагрузку не создаём
                }
                ps.setLong(1, teacherId);
                ps.setInt(2, (Integer) r[3]);
                ps.setInt(3, (Integer) r[4]);
                ps.setInt(4, (Integer) r[5]);
                ps.setString(5, (String) r[0]);
                ps.setString(6, (String) r[1]);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            // в базе другие курсы или семестры (не демо): нагрузку не создаём, программа работает дальше
            System.err.println("Демо-нагрузка не создана: " + e.getMessage());
        }
    }

    /** Демо-аудитории: {корпус, номер, вместимость, тип, оборудование}. */
    private static final Object[][] ROOMS = {
            {"A", "101", 120, "LECTURE", "проектор, микрофон"},
            {"A", "205", 40, "LECTURE", "проектор"},
            {"B", "204", 30, "COMPUTER", "30 компьютеров, проектор"},
            {"B", "310", 24, "LAB", "лабораторные стенды"}
    };

    /**
     * Демо-расписание на текущий семестр. Совпадает с демо-нагрузкой (addCourseAssignments) и не даёт
     * конфликтов: у каждой группы, преподавателя и аудитории в одном слоте не больше одного занятия.
     * {тип, курс, группа, ИИН преподавателя, корпус, номер аудитории, день 1–5, пара 1–6, чётность}.
     */
    private static final Object[][] LESSONS = {
            {"LECTURE", "CS101", "ИС-24", "780312300021", "A", "101", 1, 1, "ALL"},
            {"PRACTICE", "CS101", "ИС-24", "780312300021", "B", "204", 1, 2, "ALL"},
            {"LAB", "CS101", "ИС-24", "780312300021", "B", "310", 4, 2, "EVEN"},
            {"LECTURE", "MA101", "ИС-24", "820605400022", "A", "101", 2, 1, "ALL"},
            {"PRACTICE", "MA101", "ИС-24", "820605400022", "A", "205", 3, 3, "ODD"},
            {"PRACTICE", "EN101", "ВТ-24", "900101000011", "A", "205", 2, 2, "ALL"},
            {"PRACTICE", "EN101", "ВТ-24", "900101000011", "B", "204", 5, 4, "ALL"}
    };

    /**
     * Отдельный шаг после load(): его вызывает только Main при запуске программы. Тесты, которым нужна
     * база без аудиторий и занятий (они ставят свои), вызывают один load().
     *
     * Аудитории и занятия, чтобы экраны «Аудитории» и «Расписание» не были пустыми на показе.
     * Добавляются только в «пустую» базу: аудитории — если их нет совсем, занятия — если в текущем
     * семестре нет ни одного. Иначе после переноса или удаления демо-занятия следующий запуск вернул бы его.
     * Всё ищется по кодам (курс, группа, аудитория, слот, семестр) и ИИН, а не по id.
     */
    public void loadTimetable() {
        addRoomsAndLessons();
    }

    private void addRoomsAndLessons() {
        String roomSql = "INSERT OR IGNORE INTO rooms (building, number, capacity, type, equipment) VALUES (?, ?, ?, ?, ?)";
        String lessonSql = "INSERT OR IGNORE INTO lessons (type, course_id, teacher_id, group_id, room_id, time_slot_id, "
                + "week_parity, semester_id) "
                + "SELECT ?, c.id, ?, g.id, r.id, t.id, ?, s.id "
                + "FROM courses c, student_groups g, rooms r, time_slots t, semesters s "
                + "WHERE c.code = ? AND g.code = ? AND r.building = ? AND r.number = ? "
                + "AND t.day_of_week = ? AND t.pair_number = ? AND s.academic_year = '2026-2027' AND s.number = 1";
        try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
            if (count(st, "SELECT COUNT(*) FROM rooms") == 0) {
                try (PreparedStatement ps = c.prepareStatement(roomSql)) {
                    for (Object[] r : ROOMS) {
                        ps.setString(1, (String) r[0]);
                        ps.setString(2, (String) r[1]);
                        ps.setInt(3, (Integer) r[2]);
                        ps.setString(4, (String) r[3]);
                        ps.setString(5, (String) r[4]);
                        ps.executeUpdate();
                    }
                }
            }
            if (count(st, "SELECT COUNT(*) FROM lessons l JOIN semesters s ON s.id = l.semester_id "
                    + "WHERE s.academic_year = '2026-2027' AND s.number = 1") == 0) {
                try (PreparedStatement ps = c.prepareStatement(lessonSql)) {
                    for (Object[] l : LESSONS) {
                        Long teacherId = teachers.findByIin((String) l[3]).map(Teacher::getId).orElse(null);
                        if (teacherId == null) {
                            continue;
                        }
                        ps.setString(1, (String) l[0]);
                        ps.setLong(2, teacherId);
                        ps.setString(3, (String) l[8]);
                        ps.setString(4, (String) l[1]);
                        ps.setString(5, (String) l[2]);
                        ps.setString(6, (String) l[4]);
                        ps.setString(7, (String) l[5]);
                        ps.setInt(8, (Integer) l[6]);
                        ps.setInt(9, (Integer) l[7]);
                        ps.executeUpdate();
                    }
                }
            }
        } catch (SQLException e) {
            // таблиц расписания нет или в базе другие справочники: демо-расписание не создаём
            System.err.println("Демо-расписание не создано: " + e.getMessage());
        }
    }

    private static int count(Statement st, String sql) throws SQLException {
        try (java.sql.ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    /**
     * Оценки за два прошлых семестра (полные) и за текущий (только РК1 и РК2, экзамена ещё не было).
     * Баллы немного различаются у каждого студента, чтобы рейтинг и сортировка по GPA были видны.
     */
    private void addDemoGrades(Long studentId, int variant) {
        int[][] base = {
                {88, 92, 90},   // курс 1
                {74, 70, 78},   // курс 2
                {95, 96, 98}    // курс 3
        };
        int shift = variant * 4 - 8;   // от -8 до +12
        List<Grade> list = new ArrayList<>();
        for (long semester = 1; semester <= 2; semester++) {
            for (int course = 0; course < 3; course++) {
                int k = (int) semester * 3 - course;
                list.add(new Grade(studentId, course + 1L, semester,
                        clamp(base[course][0] + shift - k), clamp(base[course][1] + shift), clamp(base[course][2] + shift + k)));
            }
        }
        list.add(new Grade(studentId, 1L, 3L, clamp(80 + shift), clamp(76 + shift), null));
        list.add(new Grade(studentId, 2L, 3L, clamp(65 + shift), null, null));
        try {
            grades.saveAll(list);
        } catch (DataAccessException e) {
            // в базе другие курсы или семестры (не демо): оценки не создаём, программа работает дальше
            System.err.println("Демо-оценки не созданы: " + e.getMessage());
        }
    }

    private static int clamp(int score) {
        return Math.max(0, Math.min(100, score));
    }

    private void addTeacherIfMissing(String last, String first, String middle, String iin,
                                     String department, String position, int hours) throws UmsException {
        if (teachers.findByIin(iin).isEmpty()) {
            Teacher t = new Teacher(last, first, middle, department);
            t.setIin(iin);
            t.setPosition(position);
            t.setWeeklyHours(hours);
            teachers.save(t);
        }
    }

    private void addUser(String login, String password, Role role, Long personId) {
        String stored = hasher.hash(password);
        users.save(new User(login, stored, Pbkdf2PasswordHasher.saltOf(stored), role, personId, hasher));
    }
}
