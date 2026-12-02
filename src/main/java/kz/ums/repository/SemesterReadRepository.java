package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.interfaces.SemesterProvider;
import kz.ums.model.Semester;

import java.sql.ResultSet;
import java.sql.SQLException;

/** ВРЕМЕННО: чтение семестров (см. CourseReadRepository). Заменяется SemesterRepository друга. */
public class SemesterReadRepository extends AbstractJdbcRepository<Semester> implements SemesterProvider {

    public SemesterReadRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "semesters";
    }

    @Override
    protected Semester map(ResultSet rs) throws SQLException {
        Semester s = new Semester(rs.getString("academic_year"), rs.getInt("number"),
                toDate(rs.getString("start_date")), toDate(rs.getString("end_date")), rs.getInt("is_current") == 1);
        s.setId(rs.getLong("id"));
        return s;
    }

    @Override
    public Semester save(Semester entity) {
        throw new UnsupportedOperationException("Только чтение");
    }

    @Override
    public void update(Semester entity) {
        throw new UnsupportedOperationException("Только чтение");
    }
}
