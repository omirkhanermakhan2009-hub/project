package kz.ums.exception;

/**
 * У пользователя нет права на действие. Unchecked: экраны не показывают недоступные кнопки,
 * поэтому сюда попадаем только при ошибке в программе или обходе интерфейса, и обрабатывается это в одном месте.
 */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
