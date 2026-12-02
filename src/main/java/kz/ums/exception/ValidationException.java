package kz.ums.exception;

/** Данные не прошли бизнес-проверку (возраст, причина отчисления и т. п.). Сообщение можно показать пользователю как есть. */
public class ValidationException extends UmsException {

    public ValidationException(String message) {
        super(message);
    }
}
