package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.model.Grade;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class GradeRepository extends AbstractJdbcRepository<Grade> {

    private static final String UPSERT =
            "INSERT INTO grades (student_id, course_id, semester_id, rk1, rk2, exam) VALUES (?,?,?,?,?,?) "
                    + "ON CONFLICT (student_id, course_id, semester_id) "
                    + "DO UPDATE SET rk1 = excluded.rk1, rk2 = excluded.rk2, exam = excluded.exam";

    public GradeRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "grades";
    }

    @Override
    public Grade save(Grade g) {
        try {
            g.setId(insert("INSERT INTO grades (student_id, course_id, semester_id, rk1, rk2, exam) VALUES (?,?,?,?,?,?)",
                    ps -> bind(ps, g)));
            return g;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить оценку", e);
        }
    }

    @Override
    public void update(Grade g) {
        try {
            execute("UPDATE grades SET rk1=?, rk2=?, exam=? WHERE id=?", ps -> {
                ps.setObject(1, g.getRk1());
                ps.setObject(2, g.getRk2());
                ps.setObject(3, g.getExam());
                ps.setLong(4, g.getId());
            });
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось обновить оценку", e);
        }
    }

    public List<Grade> findByStudent(Long studentId) {
        return query("SELECT * FROM grades WHERE student_id = ? ORDER BY semester_id, course_id",
                ps -> ps.setLong(1, studentId));
    }

    public List<Grade> findByCourseAndSemester(Long courseId, Long semesterId) {
        return query("SELECT * FROM grades WHERE course_id = ? AND semester_id = ? ORDER BY student_id", ps -> {
            ps.setLong(1, courseId);
            ps.setLong(2, semesterId);
        });
    }

    /**
     * Сохраняет ведомость целиком в одной транзакции: либо записаны все оценки, либо ни одной.
     * Существующая оценка (студент, курс, семестр) обновляется, новая добавляется.
     */
    public void saveAll(List<Grade> grades) {
        try (Connection c = db.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(UPSERT)) {
                for (Grade g : grades) {
                    bind(ps, g);
                    ps.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException(kz.ums.util.I18n.get("err.gradebook.rollback"), e);
        }
    }

    @Override
    protected Grade map(ResultSet rs) throws SQLException {
        Grade g = new Grade(rs.getLong("student_id"), rs.getLong("course_id"), rs.getLong("semester_id"),
                intOrNull(rs, "rk1"), intOrNull(rs, "rk2"), intOrNull(rs, "exam"));
        g.setId(rs.getLong("id"));
        return g;
    }

    private static Integer intOrNull(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static void bind(PreparedStatement ps, Grade g) throws SQLException {
        ps.setLong(1, g.getStudentId());
        ps.setLong(2, g.getCourseId());
        ps.setLong(3, g.getSemesterId());
        ps.setObject(4, g.getRk1());
        ps.setObject(5, g.getRk2());
        ps.setObject(6, g.getExam());
    }
}
