package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.DuplicateCodeException;
import kz.ums.model.Course;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class CourseRepository extends AbstractReferenceRepository<Course> {

    private static final String COLUMNS =
            "code, name_kk, name_ru, credits, lecture_hours, practice_hours, lab_hours, department";

    public CourseRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "courses";
    }

    @Override
    public Course save(Course c) throws DuplicateCodeException {
        try {
            c.setId(insert("INSERT INTO courses (" + COLUMNS + ") VALUES (?,?,?,?,?,?,?,?)", ps -> bind(ps, c)));
            return c;
        } catch (SQLException e) {
            throw translate(e, c);
        }
    }

    @Override
    public void update(Course c) throws DuplicateCodeException {
        try {
            execute("UPDATE courses SET code=?, name_kk=?, name_ru=?, credits=?, lecture_hours=?, "
                    + "practice_hours=?, lab_hours=?, department=? WHERE id=?", ps -> {
                bind(ps, c);
                ps.setLong(9, c.getId());
            });
        } catch (SQLException e) {
            throw translate(e, c);
        }
    }

    public Optional<Course> findByCode(String code) {
        return queryOne("SELECT * FROM courses WHERE code = ?", ps -> ps.setString(1, code.trim().toUpperCase()));
    }

    /** Сколько записей ссылается на курс: нагрузки, оценки и занятия расписания. */
    @Override
    public int countReferences(Long courseId) {
        return countWithId("SELECT (SELECT COUNT(*) FROM course_assignments WHERE course_id = ?)"
                + " + (SELECT COUNT(*) FROM grades WHERE course_id = ?)"
                + " + (SELECT COUNT(*) FROM lessons WHERE course_id = ?)", courseId);
    }

    @Override
    protected Course map(ResultSet rs) throws SQLException {
        return map(rs, "");
    }

    /** Строка → курс. prefix — приставка колонок в JOIN-запросе LessonRepository ("c_"), здесь "". */
    static Course map(ResultSet rs, String prefix) throws SQLException {
        Course c = new Course(
                rs.getString(prefix + "code"),
                rs.getString(prefix + "name_kk"),
                rs.getString(prefix + "name_ru"),
                rs.getInt(prefix + "credits"),
                rs.getInt(prefix + "lecture_hours"),
                rs.getInt(prefix + "practice_hours"),
                rs.getInt(prefix + "lab_hours"),
                rs.getString(prefix + "department"));
        c.setId(rs.getLong(prefix + "id"));
        return c;
    }

    private static void bind(PreparedStatement ps, Course c) throws SQLException {
        ps.setString(1, c.getCode());
        ps.setString(2, c.getNameKk());
        ps.setString(3, c.getNameRu());
        ps.setInt(4, c.getCredits());
        ps.setInt(5, c.getLectureHours());
        ps.setInt(6, c.getPracticeHours());
        ps.setInt(7, c.getLabHours());
        ps.setString(8, c.getDepartment());
    }

    private DuplicateCodeException translate(SQLException e, Course c) {
        if (isUniqueViolation(e, "courses.code")) {
            return new DuplicateCodeException("course", c.getCode());
        }
        throw new DataAccessException("Не удалось сохранить курс", e);
    }
}
