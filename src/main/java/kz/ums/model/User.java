package kz.ums.model;

import kz.ums.interfaces.Authenticatable;
import kz.ums.util.PasswordHasher;

/** Учётная запись для входа. Пароль в открытом виде не хранится: только хэш и соль. */
public class User extends BaseEntity implements Authenticatable {

    private String login;
    private String passwordHash;
    private String salt;
    private Role role;
    private Long personId;
    private final PasswordHasher hasher;

    public User(String login, String passwordHash, String salt, Role role, Long personId, PasswordHasher hasher) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException(kz.ums.util.I18n.get("err.user.login"));
        }
        if (role == null) {
            throw new IllegalArgumentException(kz.ums.util.I18n.get("err.user.role"));
        }
        this.login = login.trim();
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.role = role;
        this.personId = personId;
        this.hasher = hasher;
    }

    @Override
    public boolean checkPassword(String password) {
        return password != null && hasher.verify(password, passwordHash);
    }

    @Override
    public Role getRole() {
        return role;
    }

    public String getLogin() { return login; }
    public String getPasswordHash() { return passwordHash; }
    public String getSalt() { return salt; }
    public Long getPersonId() { return personId; }
}
