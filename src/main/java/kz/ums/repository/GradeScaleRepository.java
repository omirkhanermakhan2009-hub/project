package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.model.ScaleEntry;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Читает шкалу оценок из таблицы grade_scale. Только чтение, поэтому интерфейс Repository не нужен. */
public class GradeScaleRepository {

    private final DatabaseManager db;

    public GradeScaleRepository(DatabaseManager db) {
        this.db = db;
    }

    public List<ScaleEntry> findAll() {
        try (Connection c = db.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT min_score, max_score, letter, points FROM grade_scale ORDER BY min_score")) {
            List<ScaleEntry> result = new ArrayList<>();
            while (rs.next()) {
                // баллы в базе хранятся как REAL; сразу переводим в BigDecimal с двумя знаками
                BigDecimal points = BigDecimal.valueOf(rs.getDouble("points")).setScale(2, RoundingMode.HALF_UP);
                result.add(new ScaleEntry(rs.getInt("min_score"), rs.getInt("max_score"), rs.getString("letter"), points));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось прочитать шкалу оценок", e);
        }
    }
}
