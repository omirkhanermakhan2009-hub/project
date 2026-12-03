package kz.ums.database;

import kz.ums.repository.TeacherRepository;
import kz.ums.util.Pbkdf2PasswordHasher;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DemoDataLoaderTest {

    @Test
    void demoLoadCreatesCourseAssignmentsForCurrentSemesterOnce() throws Exception {
        DatabaseManager db = DatabaseManager.forUrl("jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        try (Connection keeper = db.getConnection(); Statement st = keeper.createStatement()) {
            db.initSchema();
            DemoDataLoader loader = new DemoDataLoader(db, new Pbkdf2PasswordHasher());
            loader.load();
            loader.load();   // повторный старт программы не должен дублировать нагрузку

            TeacherRepository teachers = new TeacherRepository(db);
            long satybaldiev = teachers.findByIin("780312300021").orElseThrow().getId();
            long nurpeisova = teachers.findByIin("820605400022").orElseThrow().getId();
            long teacher1 = teachers.findByIin("900101000011").orElseThrow().getId();

            // курс -> преподаватель; все записи в текущем семестре (id 3)
            Map<Long, Long> teacherByCourse = new LinkedHashMap<>();
            try (ResultSet rs = st.executeQuery(
                    "SELECT course_id, teacher_id, semester_id FROM course_assignments ORDER BY course_id")) {
                while (rs.next()) {
                    assertEquals(3, rs.getLong("semester_id"));
                    teacherByCourse.put(rs.getLong("course_id"), rs.getLong("teacher_id"));
                }
            }
            assertEquals(Map.of(1L, satybaldiev, 2L, nurpeisova, 3L, teacher1), teacherByCourse);
            assertEquals(18, teachers.findByIin("900101000011").orElseThrow().getWeeklyHours());   // ставка для отчёта
        }
    }

    @Test
    void demoLoadDoesNotAttachWorkloadToForeignRowsWithTheSameIds() throws Exception {
        DatabaseManager db = DatabaseManager.forUrl("jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        try (Connection keeper = db.getConnection(); Statement st = keeper.createStatement()) {
            db.initSchema();
            // «чужие» данные: курс под id 1 и запись нагрузки под id 1 появились раньше демо-данных
            st.execute("INSERT INTO courses (id, code, name_kk, name_ru, credits, department) "
                    + "VALUES (1, 'XX999', 'Басқа', 'Другой курс', 2, 'Другая кафедра')");
            st.execute("INSERT INTO student_groups (id, code, specialty, admission_year) VALUES (5, 'ZZ-01', 'Другая', 2024)");
            st.execute("INSERT INTO semesters (id, academic_year, number, start_date, end_date) "
                    + "VALUES (7, '2030-2031', 1, '2030-09-01', '2030-12-31')");
            st.execute("INSERT INTO course_assignments (id, course_id, group_id, teacher_id, semester_id, lecture_pairs) "
                    + "VALUES (1, 1, 5, 99, 7, 2)");

            new DemoDataLoader(db, new Pbkdf2PasswordHasher()).load();

            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM course_assignments WHERE course_id = 1")) {
                rs.next();
                assertEquals(1, rs.getInt(1));   // к чужому курсу XX999 ничего не привязалось
            }
            // MA101 и EN101 нашлись по коду и получили нагрузку, хотя id 1 был занят
            try (ResultSet rs = st.executeQuery("SELECT c.code FROM course_assignments a JOIN courses c ON c.id = a.course_id "
                    + "WHERE a.teacher_id <> 99 ORDER BY c.code")) {
                StringBuilder codes = new StringBuilder();
                while (rs.next()) {
                    codes.append(rs.getString(1)).append(' ');
                }
                assertEquals("EN101 MA101 ", codes.toString());
            }
        }
    }
}
