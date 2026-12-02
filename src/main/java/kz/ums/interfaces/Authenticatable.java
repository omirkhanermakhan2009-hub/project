package kz.ums.interfaces;

import kz.ums.model.Role;

/** То, что может войти в систему. */
public interface Authenticatable {

    boolean checkPassword(String password);

    Role getRole();
}
