package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.interfaces.GroupProvider;
import kz.ums.model.StudentGroup;

import java.sql.ResultSet;
import java.sql.SQLException;

/** ВРЕМЕННО: чтение групп (см. CourseReadRepository). Заменяется GroupRepository и GroupService друга. */
public class GroupReadRepository extends AbstractJdbcRepository<StudentGroup> implements GroupProvider {

    public GroupReadRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "student_groups";
    }

    @Override
    protected StudentGroup map(ResultSet rs) throws SQLException {
        // wasNull() относится к последнему прочитанному столбцу, поэтому проверяем сразу после getLong
        long curator = rs.getLong("curator_id");
        Long curatorId = rs.wasNull() ? null : curator;
        StudentGroup g = new StudentGroup(rs.getString("code"), rs.getString("specialty"),
                rs.getInt("admission_year"), curatorId);
        g.setId(rs.getLong("id"));
        return g;
    }

    @Override
    public StudentGroup save(StudentGroup entity) {
        throw new UnsupportedOperationException("Только чтение");
    }

    @Override
    public void update(StudentGroup entity) {
        throw new UnsupportedOperationException("Только чтение");
    }
}
