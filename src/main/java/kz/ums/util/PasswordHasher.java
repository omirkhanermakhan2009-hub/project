package kz.ums.util;

/** Хэширование паролей. Реализация (PBKDF2) появится в задаче об авторизации. */
public interface PasswordHasher {

    /** Возвращает строку для хранения в базе (соль + хэш). */
    String hash(String password);

    /** Проверяет пароль по ранее сохранённой строке. */
    boolean verify(String password, String stored);
}
