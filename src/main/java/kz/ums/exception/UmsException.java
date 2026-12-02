package kz.ums.exception;

/** Базовое проверяемое (checked) исключение приложения: вызывающий обязан его обработать. */
public class UmsException extends Exception {

    public UmsException(String message) {
        super(message);
    }

    public UmsException(String message, Throwable cause) {
        super(message, cause);
    }
}
