package kz.ums.database;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseManagerTest {

    /** Общая in-memory база: живёт, пока открыто хотя бы одно соединение (его держит тест). */
    private static final String MEMORY_URL = "jdbc:sqlite:file:dbtest?mode=memory&cache=shared";

    @Test
    void createsTableAndStoresRow() throws Exception {
        DatabaseManager db = DatabaseManager.forUrl(MEMORY_URL);
        try (Connection keeper = db.getConnection(); Statement st = keeper.createStatement()) {
            st.execute("CREATE TABLE t (id INTEGER PRIMARY KEY, name TEXT)");
            st.execute("INSERT INTO t (name) VALUES ('UMS')");

            try (Connection other = db.getConnection();
                 ResultSet rs = other.createStatement().executeQuery("SELECT name FROM t")) {
                assertTrue(rs.next());
                assertEquals("UMS", rs.getString(1));
            }
        }
    }

    @Test
    void foreignKeysAreEnabled() throws Exception {
        try (Connection c = DatabaseManager.forUrl(MEMORY_URL).getConnection();
             ResultSet rs = c.createStatement().executeQuery("PRAGMA foreign_keys")) {
            assertTrue(rs.next());
            assertEquals(1, rs.getInt(1));
        }
    }

    @Test
    void initSchemaSkipsMissingFiles() throws Exception {
        // файлов schema/*.sql в каркасе ещё нет: вызов не должен падать
        DatabaseManager.forUrl("jdbc:sqlite:file:dbtest2?mode=memory&cache=shared").initSchema();
    }

    @Test
    void splitStatementsIgnoresCommentsAndEmptyParts() {
        String script = "-- comment\nCREATE TABLE a (id INTEGER);\n\nCREATE TABLE b (id INTEGER);\n";
        assertArrayEquals(
                new String[]{"CREATE TABLE a (id INTEGER)", "CREATE TABLE b (id INTEGER)"},
                DatabaseManager.splitStatements(script));
    }
}
