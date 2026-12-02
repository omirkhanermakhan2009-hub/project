package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.DuplicateCodeException;
import kz.ums.model.Room;
import kz.ums.model.RoomType;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class RoomRepository extends AbstractReferenceRepository<Room> {

    public RoomRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "rooms";
    }

    @Override
    public Room save(Room r) throws DuplicateCodeException {
        try {
            r.setId(insert("INSERT INTO rooms (number, building, capacity, type, equipment) VALUES (?,?,?,?,?)",
                    ps -> bind(ps, r)));
            return r;
        } catch (SQLException e) {
            throw translate(e, r);
        }
    }

    @Override
    public void update(Room r) throws DuplicateCodeException {
        try {
            execute("UPDATE rooms SET number=?, building=?, capacity=?, type=?, equipment=? WHERE id=?", ps -> {
                bind(ps, r);
                ps.setLong(6, r.getId());
            });
        } catch (SQLException e) {
            throw translate(e, r);
        }
    }

    /**
     * Пока на аудитории никто не ссылается: таблица занятий появится в 03_lessons.sql (задача 3В),
     * тогда здесь будет SELECT COUNT(*) FROM lessons WHERE room_id = ?.
     */
    @Override
    public int countReferences(Long roomId) {
        return 0;
    }

    @Override
    protected Room map(ResultSet rs) throws SQLException {
        Room r = new Room(
                rs.getString("number"),
                rs.getString("building"),
                rs.getInt("capacity"),
                RoomType.valueOf(rs.getString("type")), // в базе имя константы enum: 'LAB'
                rs.getString("equipment"));
        r.setId(rs.getLong("id"));
        return r;
    }

    private static void bind(PreparedStatement ps, Room r) throws SQLException {
        ps.setString(1, r.getNumber());
        ps.setString(2, r.getBuilding());
        ps.setInt(3, r.getCapacity());
        ps.setString(4, r.getType().name());
        ps.setString(5, r.getEquipment());
    }

    private DuplicateCodeException translate(SQLException e, Room r) {
        // ограничение UNIQUE (number, building): SQLite пишет «rooms.number, rooms.building»
        if (isUniqueViolation(e, "rooms.number")) {
            return new DuplicateCodeException("Аудитория", r.toString());
        }
        throw new DataAccessException("Не удалось сохранить аудиторию", e);
    }
}
