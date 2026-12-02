package kz.ums.model;

/**
 * Чётность недели, по которой проходит занятие.
 * ALL — каждую неделю, ODD — по нечётным, EVEN — по чётным.
 */
public enum WeekParity {
    ALL("week.all"),
    ODD("week.odd"),
    EVEN("week.even");

    private final String labelKey;

    WeekParity(String labelKey) {
        this.labelKey = labelKey;
    }

    public String getLabelKey() {
        return labelKey;
    }

    /**
     * Встречаются ли два занятия хотя бы в одну неделю.
     * ALL пересекается с любой чётностью; ODD и EVEN не пересекаются друг с другом.
     * Этим методом потом пользуется Schedulable.overlaps (задача 3В).
     */
    public boolean intersects(WeekParity other) {
        if (this == ALL || other == ALL) {
            return true;
        }
        return this == other;
    }
}
