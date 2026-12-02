package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.interfaces.Repository;
import kz.ums.model.BaseEntity;
import kz.ums.model.Person;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Повторяющийся JDBC-код в одном месте: получить соединение, выполнить запрос, закрыть всё.
 * Наследники пишут только свой SQL и превращение строки таблицы в объект (map).
 * Так SQL лежит в одном слое, а try-with-resources написан один раз, а не в каждом методе.
 */
public abstract class AbstractJdbcRepository<T extends BaseEntity> implements Repository<T, Long> {

    /** Подставляет значения в «?» запроса. */
    @FunctionalInterface
    protected interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    protected final DatabaseManager db;

    protected AbstractJdbcRepository(DatabaseManager db) {
        this.db = db;
    }

    /** Имя таблицы. Это константа наследника, а не ввод пользователя, поэтому её можно вставить в SQL. */
    protected abstract String tableName();

    /** Превращает текущую строку ResultSet в объект. */
    protected abstract T map(ResultSet rs) throws SQLException;

    @Override
    public Optional<T> findById(Long id) {
        return queryOne("SELECT * FROM " + tableName() + " WHERE id = ?", ps -> ps.setLong(1, id));
    }

    @Override
    public List<T> findAll() {
        return query("SELECT * FROM " + tableName() + " ORDER BY id", ps -> { });
    }

    @Override
    public void delete(Long id) {
        try {
            execute("DELETE FROM " + tableName() + " WHERE id = ?", ps -> ps.setLong(1, id));
        } catch (SQLException e) {
            throw new DataAccessException(kz.ums.util.I18n.format("err.db.delete", tableName()), e);
        }
    }

    protected List<T> query(String sql, Binder binder) {
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException(kz.ums.util.I18n.format("err.db.read", tableName()), e);
        }
    }

    protected Optional<T> queryOne(String sql, Binder binder) {
        List<T> list = query(sql, binder);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    /** INSERT/UPDATE/DELETE. SQLException отдаём наружу: наследник сам решит, какое исключение из неё сделать. */
    protected int execute(String sql, Binder binder) throws SQLException {
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.bind(ps);
            return ps.executeUpdate();
        }
    }

    /** INSERT и возврат сгенерированного id. */
    protected long insert(String sql, Binder binder) throws SQLException {
        try (Connection c = db.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            binder.bind(ps);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("База не вернула id новой записи");
                }
                return keys.getLong(1);
            }
        }
    }

    /** Нарушено ли ограничение UNIQUE по колонке вида «students.iin». */
    protected static boolean isUniqueViolation(SQLException e, String column) {
        String message = e.getMessage();
        return message != null && message.contains("UNIQUE") && message.contains(column);
    }

    // --- общие мелочи: даты хранятся ISO-текстом (2005-01-31) ---

    protected static String toText(LocalDate date) {
        return date == null ? null : date.toString();
    }

    protected static LocalDate toDate(String text) {
        return text == null ? null : LocalDate.parse(text);
    }

    /** Читает из строки общие поля человека (они одинаковы у студентов и преподавателей). */
    protected static void readPerson(Person p, ResultSet rs) throws SQLException {
        p.setId(rs.getLong("id"));
        p.setLastName(rs.getString("last_name"));
        p.setFirstName(rs.getString("first_name"));
        p.setMiddleName(rs.getString("middle_name"));
        p.setIin(rs.getString("iin"));
        p.setBirthDate(toDate(rs.getString("birth_date")));
        p.setEmail(rs.getString("email"));
        p.setPhone(rs.getString("phone"));
    }
}
