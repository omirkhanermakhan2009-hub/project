package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.model.BaseEntity;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Общий код репозиториев справочников (курсы, группы, аудитории, семестры).
 * Цепочка наследования: AbstractJdbcRepository (лидер: соединения, CRUD-основа)
 * → AbstractReferenceRepository (я: подсчёт ссылок перед удалением) → CourseRepository и др.
 * AbstractJdbcRepository я не меняю — это файл лидера.
 */
public abstract class AbstractReferenceRepository<T extends BaseEntity> extends AbstractJdbcRepository<T> {

    protected AbstractReferenceRepository(DatabaseManager db) {
        super(db);
    }

    /**
     * Сколько записей в других таблицах ссылается на эту. 0 — удалять можно.
     * Сервис вызывает его перед delete, чтобы бросить понятное EntityInUseException,
     * а не получить ошибку внешнего ключа из базы.
     */
    public abstract int countReferences(Long id);

    /** Выполняет SELECT с одним числом в ответе; id подставляется во все «?» запроса. */
    protected int countWithId(String sql, Long id) {
        int params = (int) sql.chars().filter(ch -> ch == '?').count();
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 1; i <= params; i++) {
                ps.setLong(i, id);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось посчитать ссылки на запись из " + tableName(), e);
        }
    }
}
