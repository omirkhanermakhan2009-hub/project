package kz.ums.model;

/**
 * Тип аудитории. Вместо «магических» чисел 1, 2, 3 в коде и в базе хранится имя константы.
 * Поле labelKey — ключ для текста в properties-файлах (kk и ru).
 */
public enum RoomType {
    LECTURE("room.type.lecture"),
    COMPUTER("room.type.computer"),
    LAB("room.type.lab");

    private final String labelKey;

    RoomType(String labelKey) {
        this.labelKey = labelKey;
    }

    public String getLabelKey() {
        return labelKey;
    }
}
