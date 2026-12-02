package kz.ums.database;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PeopleSchemaTest {

    private static final String URL = "jdbc:sqlite:file:peopleschema?mode=memory&cache=shared";

    @Test
    void schemaCreatesTablesAndScaleIsNotDuplicatedOnSecondRun() throws Exception {
        DatabaseManager db = DatabaseManager.forUrl(URL);
        try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
            db.initSchema();
            db.initSchema();   // повторный запуск при каждом старте приложения

            try (ResultSet rs = st.executeQuery("SELECT COUNT(*), MIN(points), MAX(points) FROM grade_scale")) {
                assertTrue(rs.next());
                assertEquals(11, rs.getInt(1));
                assertEquals(0.0, rs.getDouble(2), 0.001);
                assertEquals(4.0, rs.getDouble(3), 0.001);
            }

            // 01_reference.sql принадлежит другому модулю; для проверки внешнего ключа достаточно заглушки
            st.execute("CREATE TABLE IF NOT EXISTS student_groups (id INTEGER PRIMARY KEY)");
            st.execute("INSERT INTO students (last_name, first_name, iin) VALUES ('Иванов', 'Иван', '050101500123')");
            assertThrows(SQLException.class, () ->
                    st.execute("INSERT INTO students (last_name, first_name, iin) VALUES ('Петров', 'Пётр', '050101500123')"));
        }
    }
}
