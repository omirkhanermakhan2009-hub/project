package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.interfaces.CourseProvider;
import kz.ums.model.Course;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * ВРЕМЕННО: чтение курсов для экрана оценок. Полноценный CourseRepository и CourseService пишет владелец
 * справочников (промпт 3б); когда они появятся, этот класс заменяется ими.
 */
public class CourseReadRepository extends AbstractJdbcRepository<Course> implements CourseProvider {

    public CourseReadRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "courses";
    }

    @Override
    protected Course map(ResultSet rs) throws SQLException {
        Course c = new Course(rs.getString("code"), rs.getString("name_kk"), rs.getString("name_ru"),
                rs.getInt("credits"), rs.getInt("lecture_hours"), rs.getInt("practice_hours"),
                rs.getInt("lab_hours"), rs.getString("department"));
        c.setId(rs.getLong("id"));
        return c;
    }

    @Override
    public Course save(Course entity) {
        throw new UnsupportedOperationException("Только чтение");
    }

    @Override
    public void update(Course entity) {
        throw new UnsupportedOperationException("Только чтение");
    }
}
