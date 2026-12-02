package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.DuplicateCodeException;
import kz.ums.model.StudentGroup;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Optional;

public class GroupRepository extends AbstractReferenceRepository<StudentGroup> {

    public GroupRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "student_groups";
    }

    @Override
    public StudentGroup save(StudentGroup g) throws DuplicateCodeException {
        try {
            g.setId(insert("INSERT INTO student_groups (code, specialty, admission_year, curator_id) VALUES (?,?,?,?)",
                    ps -> bind(ps, g)));
            return g;
        } catch (SQLException e) {
            throw translate(e, g);
        }
    }

    @Override
    public void update(StudentGroup g) throws DuplicateCodeException {
        try {
            execute("UPDATE student_groups SET code=?, specialty=?, admission_year=?, curator_id=? WHERE id=?", ps -> {
                bind(ps, g);
                ps.setLong(5, g.getId());
            });
        } catch (SQLException e) {
            throw translate(e, g);
        }
    }

    public Optional<StudentGroup> findByCode(String code) {
        return queryOne("SELECT * FROM student_groups WHERE code = ?",
                ps -> ps.setString(1, code.trim().toUpperCase()));
    }

    /** На группу ссылаются студенты, нагрузки и занятия расписания. */
    @Override
    public int countReferences(Long groupId) {
        return countWithId("SELECT (SELECT COUNT(*) FROM students WHERE group_id = ?)"
                + " + (SELECT COUNT(*) FROM course_assignments WHERE group_id = ?)"
                + " + (SELECT COUNT(*) FROM lessons WHERE group_id = ?)", groupId);
    }

    @Override
    protected StudentGroup map(ResultSet rs) throws SQLException {
        return map(rs, "");
    }

    /** Строка → группа. prefix — приставка колонок в JOIN-запросе LessonRepository ("g_"), здесь "". */
    static StudentGroup map(ResultSet rs, String prefix) throws SQLException {
        long curator = rs.getLong(prefix + "curator_id");
        Long curatorId = rs.wasNull() ? null : curator; // getLong возвращает 0 для NULL, поэтому wasNull
        StudentGroup g = new StudentGroup(
                rs.getString(prefix + "code"),
                rs.getString(prefix + "specialty"),
                rs.getInt(prefix + "admission_year"),
                curatorId);
        g.setId(rs.getLong(prefix + "id"));
        return g;
    }

    private static void bind(PreparedStatement ps, StudentGroup g) throws SQLException {
        ps.setString(1, g.getCode());
        ps.setString(2, g.getSpecialty());
        ps.setInt(3, g.getAdmissionYear());
        if (g.getCuratorId() == null) {
            ps.setNull(4, Types.INTEGER);
        } else {
            ps.setLong(4, g.getCuratorId());
        }
    }

    private DuplicateCodeException translate(SQLException e, StudentGroup g) {
        if (isUniqueViolation(e, "student_groups.code")) {
            return new DuplicateCodeException("Группа", g.getCode());
        }
        throw new DataAccessException("Не удалось сохранить группу", e);
    }
}
