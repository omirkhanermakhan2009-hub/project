package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.model.Role;
import kz.ums.model.User;
import kz.ums.util.PasswordHasher;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class UserRepository extends AbstractJdbcRepository<User> {

    private final PasswordHasher hasher;

    public UserRepository(DatabaseManager db, PasswordHasher hasher) {
        super(db);
        this.hasher = hasher;
    }

    @Override
    protected String tableName() {
        return "users";
    }

    @Override
    public User save(User u) {
        try {
            u.setId(insert("INSERT INTO users (login, password_hash, salt, role, person_id) VALUES (?,?,?,?,?)", ps -> {
                ps.setString(1, u.getLogin());
                ps.setString(2, u.getPasswordHash());
                ps.setString(3, u.getSalt());
                ps.setString(4, u.getRole().name());
                ps.setObject(5, u.getPersonId());
            }));
            return u;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить пользователя (логин занят?)", e);
        }
    }

    @Override
    public void update(User u) {
        try {
            execute("UPDATE users SET login=?, password_hash=?, salt=?, role=?, person_id=? WHERE id=?", ps -> {
                ps.setString(1, u.getLogin());
                ps.setString(2, u.getPasswordHash());
                ps.setString(3, u.getSalt());
                ps.setString(4, u.getRole().name());
                ps.setObject(5, u.getPersonId());
                ps.setLong(6, u.getId());
            });
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось обновить пользователя", e);
        }
    }

    public Optional<User> findByLogin(String login) {
        return queryOne("SELECT * FROM users WHERE login = ?", ps -> ps.setString(1, login));
    }

    @Override
    protected User map(ResultSet rs) throws SQLException {
        long person = rs.getLong("person_id");
        Long personId = rs.wasNull() ? null : person;
        User u = new User(rs.getString("login"), rs.getString("password_hash"), rs.getString("salt"),
                Role.valueOf(rs.getString("role")), personId, hasher);
        u.setId(rs.getLong("id"));
        return u;
    }
}
