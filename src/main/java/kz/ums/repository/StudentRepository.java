package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.DuplicateIinException;
import kz.ums.model.Student;
import kz.ums.model.StudentStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class StudentRepository extends AbstractJdbcRepository<Student> {

    private static final String COLUMNS =
            "last_name, first_name, middle_name, iin, birth_date, email, phone, group_id, status, status_reason, enrolled_on";

    public StudentRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "students";
    }

    @Override
    public Student save(Student s) throws DuplicateIinException {
        try {
            long id = insert("INSERT INTO students (" + COLUMNS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?)", ps -> bind(ps, s, 1));
            s.setId(id);
            return s;
        } catch (SQLException e) {
            throw translate(e, s);
        }
    }

    @Override
    public void update(Student s) throws DuplicateIinException {
        try {
            execute("UPDATE students SET last_name=?, first_name=?, middle_name=?, iin=?, birth_date=?, email=?, "
                    + "phone=?, group_id=?, status=?, status_reason=?, enrolled_on=? WHERE id=?", ps -> {
                bind(ps, s, 1);
                ps.setLong(12, s.getId());
            });
        } catch (SQLException e) {
            throw translate(e, s);
        }
    }

    /** Меняет только группу (groupId == null снимает студента с группы). */
    public void updateGroup(Long studentId, Long groupId) {
        try {
            execute("UPDATE students SET group_id = ? WHERE id = ?", ps -> {
                ps.setObject(1, groupId);
                ps.setLong(2, studentId);
            });
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось перевести студента в группу", e);
        }
    }

    public Optional<Student> findByIin(String iin) {
        return queryOne("SELECT * FROM students WHERE iin = ?", ps -> ps.setString(1, iin));
    }

    public List<Student> findByGroup(Long groupId) {
        return query("SELECT * FROM students WHERE group_id = ? ORDER BY last_name, first_name",
                ps -> ps.setLong(1, groupId));
    }

    /** Поиск по части ФИО или ИИН, без учёта регистра (в том числе у кириллицы). */
    public List<Student> search(String text) {
        String pattern = "%" + escapeLike(text.trim().toLowerCase(java.util.Locale.ROOT)) + "%";
        return query("SELECT * FROM students WHERE "
                        + "ulower(last_name || ' ' || first_name || ' ' || COALESCE(middle_name, '')) LIKE ? ESCAPE '\\' "
                        + "OR iin LIKE ? ESCAPE '\\' ORDER BY last_name, first_name",
                ps -> {
                    ps.setString(1, pattern);
                    ps.setString(2, pattern);
                });
    }

    /** Знаки % и _ в LIKE означают «любые символы»; экранируем их, чтобы искать как обычный текст. */
    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    protected Student map(ResultSet rs) throws SQLException {
        Student s = new Student();
        readPerson(s, rs);
        long group = rs.getLong("group_id");
        s.setGroupId(rs.wasNull() ? null : group);
        s.setStatus(StudentStatus.valueOf(rs.getString("status")));
        s.setStatusReason(rs.getString("status_reason"));
        s.setEnrolledOn(toDate(rs.getString("enrolled_on")));
        return s;
    }

    private static void bind(java.sql.PreparedStatement ps, Student s, int from) throws SQLException {
        int i = from;
        ps.setString(i++, s.getLastName());
        ps.setString(i++, s.getFirstName());
        ps.setString(i++, s.getMiddleName());
        ps.setString(i++, s.getIin());
        ps.setString(i++, toText(s.getBirthDate()));
        ps.setString(i++, s.getEmail());
        ps.setString(i++, s.getPhone());
        ps.setObject(i++, s.getGroupId());
        ps.setString(i++, s.getStatus().name());
        ps.setString(i++, s.getStatusReason());
        ps.setString(i, toText(s.getEnrolledOn()));
    }

    /** Нарушение UNIQUE по ИИН превращаем в понятное checked-исключение, остальное — в DataAccessException. */
    private DuplicateIinException translate(SQLException e, Student s) {
        if (isUniqueViolation(e, "students.iin")) {
            return new DuplicateIinException(s.getIin());
        }
        throw new DataAccessException(kz.ums.util.I18n.get("err.db.saveStudent"), e);
    }
}
