package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.model.TimeSlot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Сетка слотов только для чтения: 30 слотов создаёт 01_reference.sql, из программы их не меняют.
 * Поэтому класс не реализует Repository (там были бы save/delete, которые нельзя вызывать).
 */
public class TimeSlotRepository {

    private final DatabaseManager db;

    public TimeSlotRepository(DatabaseManager db) {
        this.db = db;
    }

    public List<TimeSlot> findAll() {
        return query("SELECT * FROM time_slots ORDER BY day_of_week, pair_number", null);
    }

    public Optional<TimeSlot> findById(Long id) {
        List<TimeSlot> list = query("SELECT * FROM time_slots WHERE id = ?", ps -> ps.setLong(1, id));
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    /** Слот по дню и номеру пары, например find(MONDAY, 1). */
    public Optional<TimeSlot> find(DayOfWeek day, int pairNumber) {
        List<TimeSlot> list = query("SELECT * FROM time_slots WHERE day_of_week = ? AND pair_number = ?", ps -> {
            ps.setInt(1, day.getValue());
            ps.setInt(2, pairNumber);
        });
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    /** Строка таблицы → слот. Статический: им же пользуется LessonRepository при JOIN (с префиксом колонок). */
    static TimeSlot map(ResultSet rs, String prefix) throws SQLException {
        TimeSlot slot = new TimeSlot(
                DayOfWeek.of(rs.getInt(prefix + "day_of_week")),
                rs.getInt(prefix + "pair_number"),
                LocalTime.parse(rs.getString(prefix + "start_time")),
                LocalTime.parse(rs.getString(prefix + "end_time")));
        slot.setId(rs.getLong(prefix + "id"));
        return slot;
    }

    private List<TimeSlot> query(String sql, AbstractJdbcRepository.Binder binder) {
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (binder != null) { // null — запрос без параметров
                binder.bind(ps);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<TimeSlot> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs, ""));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка чтения слотов расписания", e);
        }
    }
}
