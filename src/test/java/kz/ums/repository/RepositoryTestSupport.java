package kz.ums.repository;

import kz.ums.database.DatabaseManager;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/**
 * Своя in-memory база на каждый тест. Живёт, пока открыт keeper (одно соединение держит базу в памяти).
 * Справочные строки (группы, курсы, семестр) нужны для внешних ключей. Если настоящей 01_reference.sql
 * в проекте ещё нет, таблицы заменяются заглушками с одним столбцом id.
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

            seed(st,
                    "INSERT INTO student_groups (id, code, specialty, admission_year) VALUES (1,'G-1','CS',2024), (2,'G-2','CS',2024)",
                    "INSERT INTO student_groups (id) VALUES (1), (2)");
            seed(st,
                    "INSERT INTO courses (id, code, name_kk, name_ru, credits, department) VALUES "
                            + "(1,'C-1','Курс 1','Курс 1',3,'IT'), (2,'C-2','Курс 2','Курс 2',4,'IT')",
                    "INSERT INTO courses (id) VALUES (1), (2)");
            seed(st,
                    "INSERT INTO semesters (id, academic_year, number, start_date, end_date, is_current) "
                            + "VALUES (1,'2030-2031',1,'2030-09-01','2030-12-31',1), "
                            + "(2,'2030-2031',2,'2031-01-15','2031-05-31',0)",
                    "INSERT INTO semesters (id) VALUES (1), (2)");
        }
    }

    /** Пробует вставить строки настоящей схемы; если таблица-заглушка, вставляет только id. */
    private static void seed(Statement st, String full, String stub) throws SQLException {
        try {
            st.execute(full);
        } catch (SQLException e) {
            st.execute(stub);
        }
    }

    @Override
    public void close() throws SQLException {
        keeper.close();
    }
}
