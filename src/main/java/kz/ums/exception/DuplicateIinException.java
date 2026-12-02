package kz.ums.exception;

/** Человек с таким ИИН уже есть. Checked: вызывающий обязан показать понятное сообщение. */
public class DuplicateIinException extends UmsException {

    private final String iin;

    public DuplicateIinException(String iin) {
        super("Человек с ИИН " + iin + " уже есть в системе");
        this.iin = iin;
    }

    public String getIin() {
        return iin;
    }
}
