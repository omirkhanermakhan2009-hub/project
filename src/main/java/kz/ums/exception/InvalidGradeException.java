package kz.ums.exception;

/** Балл вне диапазона 0–100. Checked: преподаватель должен увидеть сообщение и исправить ввод. */
public class InvalidGradeException extends UmsException {

    private final int value;

    public InvalidGradeException(String fieldName, int value) {
        super("Балл «" + fieldName + "» должен быть от 0 до 100, введено " + value);
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}
