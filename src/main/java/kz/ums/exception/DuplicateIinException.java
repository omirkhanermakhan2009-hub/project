package kz.ums.exception;

import kz.ums.util.I18n;

/** Человек с таким ИИН уже есть. Checked: вызывающий обязан показать понятное сообщение. */
public class DuplicateIinException extends UmsException {

    private final String iin;

    public DuplicateIinException(String iin) {
        super(I18n.format("err.duplicateIin", iin));
        this.iin = iin;
    }

    public String getIin() {
        return iin;
    }
}
