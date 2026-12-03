package kz.ums.service;

import kz.ums.exception.AuthenticationException;
import kz.ums.exception.UmsException;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.User;
import kz.ums.repository.UserRepository;
import kz.ums.util.I18n;
import kz.ums.util.PasswordHasher;
import kz.ums.util.Pbkdf2PasswordHasher;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Вход и регистрация пользователей. Блокирует логин на 5 минут после 5 неудачных попыток подряд. */
public class AuthService {

    static final int MAX_FAILURES = 5;
    static final Duration LOCK_TIME = Duration.ofMinutes(5);
    static final int MIN_PASSWORD_LENGTH = 8;

    /**
     * Ключи сообщений (тексты на ru и kk лежат в i18n/messages_*.properties).
     * Одно и то же сообщение для «нет такого логина» и «неверный пароль»: по ответу нельзя узнать, какие логины есть.
     */
    static final String BAD_CREDENTIALS = "err.auth.bad";
    static final String LOCKED = "err.auth.locked";

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final Clock clock;
    private final String dummyHash;

    private final Map<String, Integer> failures = new HashMap<>();
    private final Map<String, Instant> lockedUntil = new HashMap<>();

    public AuthService(UserRepository users, PasswordHasher hasher, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.clock = clock;
        // Для несуществующего логина всё равно считаем хэш: время ответа не выдаёт, что логина нет
        this.dummyHash = hasher.hash("dummy-password");
    }

    public AuthService(UserRepository users, PasswordHasher hasher) {
        this(users, hasher, Clock.systemUTC());
    }

    public synchronized User login(String login, String password) throws AuthenticationException {
        String key = login == null ? "" : login.trim();
        Instant now = clock.instant();

        Instant until = lockedUntil.get(key);
        if (until != null) {
            if (now.isBefore(until)) {
                throw new AuthenticationException(I18n.get(LOCKED));
            }
            lockedUntil.remove(key);   // срок блокировки прошёл
            failures.remove(key);
        }

        Optional<User> user = users.findByLogin(key);
        boolean ok;
        if (user.isPresent()) {
            ok = user.get().checkPassword(password);
        } else {
            hasher.verify(password == null ? "" : password, dummyHash);
            ok = false;
        }

        if (!ok) {
            int count = failures.merge(key, 1, Integer::sum);
            if (count >= MAX_FAILURES) {
                lockedUntil.put(key, now.plus(LOCK_TIME));
            }
            throw new AuthenticationException(I18n.get(BAD_CREDENTIALS));
        }

        failures.remove(key);
        SessionContext.getInstance().setCurrentUser(user.get());
        return user.get();
    }

    public void logout() {
        SessionContext.getInstance().clear();
    }

    /** Создаёт учётную запись. Может только тот, у кого есть право MANAGE_USERS (ADMIN). */
    public User registerUser(String login, String password, Role role, Long personId) throws UmsException {
        AccessPolicy.require(Permission.MANAGE_USERS);
        if (login == null || login.isBlank()) {
            throw new UmsException(I18n.get("err.user.login"));
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new UmsException(I18n.format("err.auth.passwordShort", String.valueOf(MIN_PASSWORD_LENGTH)));
        }
        if (users.findByLogin(login.trim()).isPresent()) {
            throw new UmsException(I18n.format("err.auth.loginTaken", login.trim()));
        }
        String stored = hasher.hash(password);
        User user = new User(login, stored, Pbkdf2PasswordHasher.saltOf(stored), role, personId, hasher);
        return users.save(user);
    }
}
