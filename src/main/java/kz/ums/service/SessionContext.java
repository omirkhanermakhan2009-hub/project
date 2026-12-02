package kz.ums.service;

import kz.ums.model.Role;
import kz.ums.model.User;

/** Кто сейчас вошёл. Одиночка: в приложении один пользователь за раз, и его видят все экраны. */
public final class SessionContext {

    private static final SessionContext INSTANCE = new SessionContext();

    private User currentUser;

    private SessionContext() {
    }

    public static SessionContext getInstance() {
        return INSTANCE;
    }

    public User getCurrentUser() { return currentUser; }

    public void setCurrentUser(User user) { this.currentUser = user; }

    public boolean isLoggedIn() { return currentUser != null; }

    /** Роль вошедшего или null, если никто не вошёл. */
    public Role getRole() { return currentUser == null ? null : currentUser.getRole(); }

    public void clear() { currentUser = null; }
}
