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
        SessionContext.getInstance().setCurrentUser(new User("test-" + role, null, null, role, null, null));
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
