package kz.ums.repository;

import kz.ums.database.DatabaseManager;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/**
 * Своя in-memory база на каждый тест. Живёт, пока открыт keeper (одно соединение держит базу в памяти).
 * Таблицы друга (01_reference.sql) пока заменены заглушками с одним столбцом id.
 */
public final class RepositoryTestSupport implements AutoCloseable {

    public final DatabaseManager db;
    private final Connection keeper;

    public RepositoryTestSupport() throws SQLException {
        db = DatabaseManager.forUrl("jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        keeper = db.getConnection();
        db.initSchema();
        try (Statement st = keeper.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS student_groups (id INTEGER PRIMARY KEY)");
            st.execute("CREATE TABLE IF NOT EXISTS courses (id INTEGER PRIMARY KEY)");
            st.execute("CREATE TABLE IF NOT EXISTS semesters (id INTEGER PRIMARY KEY)");
            st.execute("INSERT OR IGNORE INTO student_groups (id) VALUES (1), (2)");
            st.execute("INSERT OR IGNORE INTO courses (id) VALUES (1), (2)");
            st.execute("INSERT OR IGNORE INTO semesters (id) VALUES (1)");
        }
    }

    @Override
    public void close() throws SQLException {
        keeper.close();
    }
}
