package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.DuplicateCodeException;
import kz.ums.model.Semester;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class SemesterRepository extends AbstractReferenceRepository<Semester> {

    public SemesterRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "semesters";
    }

    @Override
    public Semester save(Semester s) throws DuplicateCodeException {
        try {
            s.setId(insert("INSERT INTO semesters (academic_year, number, start_date, end_date, is_current) "
                    + "VALUES (?,?,?,?,?)", ps -> bind(ps, s)));
            return s;
        } catch (SQLException e) {
            throw translate(e, s);
        }
    }

    @Override
    public void update(Semester s) throws DuplicateCodeException {
        try {
            execute("UPDATE semesters SET academic_year=?, number=?, start_date=?, end_date=?, is_current=? "
                    + "WHERE id=?", ps -> {
                bind(ps, s);
                ps.setLong(6, s.getId());
            });
        } catch (SQLException e) {
            throw translate(e, s);
        }
    }

    /** Текущий семестр (отмечен is_current = 1). */
    public Optional<Semester> findCurrent() {
        return queryOne("SELECT * FROM semesters WHERE is_current = 1 ORDER BY id LIMIT 1", ps -> { });
    }

    /** Снимает отметку «текущий» со всех семестров — перед тем как отметить новый. */
    public void clearCurrent() {
        try {
            execute("UPDATE semesters SET is_current = 0 WHERE is_current = 1", ps -> { });
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сбросить текущий семестр", e);
        }
    }

    /** На семестр ссылаются нагрузки, оценки и занятия расписания. */
    @Override
    public int countReferences(Long semesterId) {
        return countWithId("SELECT (SELECT COUNT(*) FROM course_assignments WHERE semester_id = ?)"
                + " + (SELECT COUNT(*) FROM grades WHERE semester_id = ?)"
                + " + (SELECT COUNT(*) FROM lessons WHERE semester_id = ?)", semesterId);
    }

    @Override
    protected Semester map(ResultSet rs) throws SQLException {
        return map(rs, "");
    }

    /** Строка → семестр. prefix — приставка колонок в JOIN-запросе LessonRepository ("s_"), здесь "". */
    static Semester map(ResultSet rs, String prefix) throws SQLException {
        Semester s = new Semester(
                rs.getString(prefix + "academic_year"),
                rs.getInt(prefix + "number"),
                toDate(rs.getString(prefix + "start_date")),
                toDate(rs.getString(prefix + "end_date")),
                rs.getInt(prefix + "is_current") == 1);
        s.setId(rs.getLong(prefix + "id"));
        return s;
    }

    private static void bind(PreparedStatement ps, Semester s) throws SQLException {
        ps.setString(1, s.getAcademicYear());
        ps.setInt(2, s.getNumber());
        ps.setString(3, toText(s.getStartDate()));
        ps.setString(4, toText(s.getEndDate()));
        ps.setInt(5, s.isCurrent() ? 1 : 0);
    }

    private DuplicateCodeException translate(SQLException e, Semester s) {
        if (isUniqueViolation(e, "semesters.academic_year")) {
            return new DuplicateCodeException("semester", s.getAcademicYear() + "/" + s.getNumber());
        }
        throw new DataAccessException("Не удалось сохранить семестр", e);
    }
}
