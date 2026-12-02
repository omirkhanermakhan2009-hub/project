package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.DuplicateIinException;
import kz.ums.model.Teacher;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class TeacherRepository extends AbstractJdbcRepository<Teacher> {

    private static final String COLUMNS =
            "last_name, first_name, middle_name, iin, birth_date, email, phone, department, position, degree, weekly_hours";

    public TeacherRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "teachers";
    }

    @Override
    public Teacher save(Teacher t) throws DuplicateIinException {
        try {
            t.setId(insert("INSERT INTO teachers (" + COLUMNS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?)", ps -> bind(ps, t)));
            return t;
        } catch (SQLException e) {
            throw translate(e, t);
        }
    }

    @Override
    public void update(Teacher t) throws DuplicateIinException {
        try {
            execute("UPDATE teachers SET last_name=?, first_name=?, middle_name=?, iin=?, birth_date=?, email=?, "
                    + "phone=?, department=?, position=?, degree=?, weekly_hours=? WHERE id=?", ps -> {
                bind(ps, t);
                ps.setLong(12, t.getId());
            });
        } catch (SQLException e) {
            throw translate(e, t);
        }
    }

    public Optional<Teacher> findByIin(String iin) {
        return queryOne("SELECT * FROM teachers WHERE iin = ?", ps -> ps.setString(1, iin));
    }

    @Override
    protected Teacher map(ResultSet rs) throws SQLException {
        Teacher t = new Teacher();
        readPerson(t, rs);
        t.setDepartment(rs.getString("department"));
        t.setPosition(rs.getString("position"));
        t.setDegree(rs.getString("degree"));
        t.setWeeklyHours(rs.getInt("weekly_hours"));
        return t;
    }

    private static void bind(PreparedStatement ps, Teacher t) throws SQLException {
        ps.setString(1, t.getLastName());
        ps.setString(2, t.getFirstName());
        ps.setString(3, t.getMiddleName());
        ps.setString(4, t.getIin());
        ps.setString(5, toText(t.getBirthDate()));
        ps.setString(6, t.getEmail());
        ps.setString(7, t.getPhone());
        ps.setString(8, t.getDepartment());
        ps.setString(9, t.getPosition());
        ps.setString(10, t.getDegree());
        ps.setInt(11, t.getWeeklyHours());
    }

    private DuplicateIinException translate(SQLException e, Teacher t) {
        if (isUniqueViolation(e, "teachers.iin")) {
            return new DuplicateIinException(t.getIin());
        }
        throw new DataAccessException(kz.ums.util.I18n.get("err.db.saveTeacher"), e);
    }
}
