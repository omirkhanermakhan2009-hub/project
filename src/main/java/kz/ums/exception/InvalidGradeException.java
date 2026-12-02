package kz.ums.exception;

import kz.ums.util.I18n;

/** Балл вне диапазона 0–100. Checked: преподаватель должен увидеть сообщение и исправить ввод. */
public class InvalidGradeException extends UmsException {

    private final int value;

    /** fieldName — название поля на языке интерфейса («РК1», «Экзамен» / «Емтихан»). */
    public InvalidGradeException(String fieldName, int value) {
        super(I18n.format("err.grade.range", fieldName, String.valueOf(value)));
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}
