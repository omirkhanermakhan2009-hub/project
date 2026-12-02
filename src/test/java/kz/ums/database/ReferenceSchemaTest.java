package kz.ums.database;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Проверяет schema/01_reference.sql на SQLite в памяти.
 * Скрипт режется DatabaseManager.splitStatements (лидера): по ';' и без строк-комментариев.
 * Поэтому в схеме нельзя писать ';' внутри строк, комментариев и триггеров.
 * База в памяти живёт, пока открыто одно соединение, поэтому initSchema() здесь не подходит.
 */
class ReferenceSchemaTest {

    private Connection connection;

    @BeforeEach
    void setUp() throws Exception {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        runScript();
    }

    @AfterEach
    void tearDown() throws SQLException {
        connection.close();
    }

    private void runScript() throws IOException, SQLException {
        String sql;
        try (InputStream in = getClass().getResourceAsStream("/schema/01_reference.sql")) {
            assertNotNull(in, "schema/01_reference.sql не найден в resources");
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        // режем скрипт тем же методом, что и DatabaseManager при старте программы
        try (Statement st = connection.createStatement()) {
            for (String command : DatabaseManager.splitStatements(sql)) {
                st.execute(command);
            }
        }
    }

    private int count(String sql) throws SQLException {
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            return rs.getInt(1);
        }
    }

    @Test
    void gridHasThirtySlots() throws SQLException {
        assertEquals(30, count("SELECT COUNT(*) FROM time_slots"));
        assertEquals(6, count("SELECT COUNT(*) FROM time_slots WHERE day_of_week = 1"));
    }

    /** Тот же путь, что при запуске программы: DatabaseManager.initSchema() на файле базы, дважды. */
    @Test
    void databaseManagerCreatesReferenceTables(@TempDir Path dir) throws SQLException {
        DatabaseManager db = DatabaseManager.forUrl("jdbc:sqlite:" + dir.resolve("test.db"));
        db.initSchema();
        db.initSchema();
        try (Connection c = db.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM time_slots")) {
            assertEquals(30, rs.getInt(1));
        }
    }

    @Test
    void scriptCanRunTwiceWithoutDuplicates() throws Exception {
        runScript();
        assertEquals(30, count("SELECT COUNT(*) FROM time_slots"));
    }

    @Test
    void duplicateCourseCodeIsRejected() throws SQLException {
        String insert = "INSERT INTO courses (code, name_kk, name_ru, credits, department) "
                + "VALUES ('CS101', 'Атауы', 'Название', 5, 'ИТ')";
        try (Statement st = connection.createStatement()) {
            st.execute(insert);
            assertThrows(SQLException.class, () -> st.execute(insert));
        }
    }

    @Test
    void sameRoomNumberAllowedInDifferentBuildings() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("INSERT INTO rooms (number, building, capacity, type) VALUES ('101', 'A', 30, 'LECTURE')");
            st.execute("INSERT INTO rooms (number, building, capacity, type) VALUES ('101', 'B', 30, 'LAB')");
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO rooms (number, building, capacity, type) VALUES ('101', 'A', 20, 'LAB')"));
        }
        assertEquals(2, count("SELECT COUNT(*) FROM rooms"));
    }

    @Test
    void assignmentToMissingCourseIsRejected() throws SQLException {
        try (Statement st = connection.createStatement()) {
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO course_assignments (course_id, group_id, teacher_id, semester_id, lecture_pairs) "
                            + "VALUES (999, 999, 1, 999, 1)"));
        }
    }
}
