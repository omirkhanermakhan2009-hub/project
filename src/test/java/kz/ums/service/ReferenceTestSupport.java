package kz.ums.service;

import kz.ums.model.Role;
import kz.ums.model.User;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import kz.ums.database.DatabaseManager;

/** Мелочи для тестов справочников: войти под ролью и выполнить SQL для подготовки данных. */
final class ReferenceTestSupport {

    private ReferenceTestSupport() {
    }

    /** Войти под ролью. Пароль в тестах сервисов не нужен, поэтому хэша нет. */
    static void loginAs(Role role) {
        loginAs(role, null);
    }

    /** personId — id студента или преподавателя, за которого входим (нужен для «своего» расписания). */
    static void loginAs(Role role, Long personId) {
        SessionContext.getInstance().setCurrentUser(new User("test-" + role, null, null, role, personId, null));
    }

    /** Вставляет строку и возвращает её id (для таблиц лидера, у которых в тесте нужен только id). */
    static long insert(DatabaseManager db, String sql) throws SQLException {
        try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate(sql);
            try (java.sql.ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                return rs.getLong(1);
            }
        }
    }

    static void logout() {
        SessionContext.getInstance().clear();
    }

    static void sql(DatabaseManager db, String sql) throws SQLException {
        try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }
}
