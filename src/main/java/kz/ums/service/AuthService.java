package kz.ums.service;

import kz.ums.exception.AuthenticationException;
import kz.ums.exception.UmsException;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.User;
import kz.ums.repository.UserRepository;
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

    /** Одно и то же сообщение для «нет такого логина» и «неверный пароль»: по ответу нельзя узнать, какие логины есть. */
    static final String BAD_CREDENTIALS = "Неверный логин или пароль";
    static final String LOCKED = "Слишком много неудачных попыток. Повторите вход через 5 минут";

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
                throw new AuthenticationException(LOCKED);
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
            throw new AuthenticationException(BAD_CREDENTIALS);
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
            throw new UmsException("Логин не может быть пустым");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new UmsException("Пароль должен быть не короче " + MIN_PASSWORD_LENGTH + " символов");
        }
        if (users.findByLogin(login.trim()).isPresent()) {
            throw new UmsException("Логин «" + login.trim() + "» уже занят");
        }
        String stored = hasher.hash(password);
        User user = new User(login, stored, Pbkdf2PasswordHasher.saltOf(stored), role, personId, hasher);
        return users.save(user);
    }
}
