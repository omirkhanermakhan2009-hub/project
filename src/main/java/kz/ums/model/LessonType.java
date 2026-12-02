package kz.ums.model;

/**
 * Вид занятия. В базе хранится имя константы ('LECTURE'), по нему LessonRepository
 * выбирает, какой подкласс Lesson создать. shortLabel — подпись в сетке расписания,
 * чтобы вид был понятен не только по цвету.
 */
public enum LessonType {
    LECTURE("lesson.type.lecture", "ЛЕК"),
    PRACTICE("lesson.type.practice", "ПР"),
    LAB("lesson.type.lab", "ЛАБ");

    private final String labelKey;
    private final String shortLabel;

    LessonType(String labelKey, String shortLabel) {
        this.labelKey = labelKey;
        this.shortLabel = shortLabel;
    }

    public String getLabelKey() {
        return labelKey;
    }

    public String getShortLabel() {
        return shortLabel;
    }
}
