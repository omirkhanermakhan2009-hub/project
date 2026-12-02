package kz.ums.exception;

/** Вход не удался (неверные данные или логин временно заблокирован). Checked: экран входа обязан его показать. */
public class AuthenticationException extends UmsException {

    public AuthenticationException(String message) {
        super(message);
    }
}
