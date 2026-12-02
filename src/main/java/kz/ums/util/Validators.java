package kz.ums.util;

import java.util.regex.Pattern;

/** Общие проверки данных. */
public final class Validators {

    private static final Pattern IIN = Pattern.compile("\\d{12}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private Validators() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** ИИН — ровно 12 цифр. */
    public static boolean isValidIin(String iin) {
        return iin != null && IIN.matcher(iin).matches();
    }

    /** Простая проверка e-mail: что-то@что-то.что-то. */
    public static boolean isValidEmail(String email) {
        return email != null && EMAIL.matcher(email).matches();
    }
}
