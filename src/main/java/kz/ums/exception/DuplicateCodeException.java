package kz.ums.exception;

/**
 * Запись справочника с таким кодом уже есть (курс CS101, группа SE-2401, аудитория A-101).
 * Checked: вызывающий обязан показать понятное сообщение, а не упасть.
 */
public class DuplicateCodeException extends UmsException {

    private final String code;

    public DuplicateCodeException(String what, String code) {
        super(what + " с кодом " + code + " уже есть");
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
