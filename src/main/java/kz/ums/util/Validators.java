package kz.ums.util;

/** Общие проверки данных. Пока каркас: методы добавляются по мере появления моделей. */
public final class Validators {

    private Validators() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
