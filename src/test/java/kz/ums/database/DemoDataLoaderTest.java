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
        }
    }
}
