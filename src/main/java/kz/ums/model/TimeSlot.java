package kz.ums.model;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Слот сетки расписания: день недели + номер пары + время начала и конца.
 * Сетка: 5 учебных дней (понедельник–пятница) × 6 пар.
 */
public final class TimeSlot extends BaseEntity {

    public static final int FIRST_PAIR = 1;
    public static final int LAST_PAIR = 6;

    private DayOfWeek dayOfWeek;
    private int pairNumber;
    private LocalTime start;
    private LocalTime end;

    public TimeSlot(DayOfWeek dayOfWeek, int pairNumber, LocalTime start, LocalTime end) {
        setDayOfWeek(dayOfWeek);
        setPairNumber(pairNumber);
        setTime(start, end);
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    /** Только будние дни: суббота и воскресенье в сетке не участвуют. */
    public void setDayOfWeek(DayOfWeek dayOfWeek) {
        if (dayOfWeek == null || dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            throw new IllegalArgumentException("День должен быть с понедельника по пятницу: " + dayOfWeek);
        }
        this.dayOfWeek = dayOfWeek;
    }

    public int getPairNumber() {
        return pairNumber;
    }

    public void setPairNumber(int pairNumber) {
        if (pairNumber < FIRST_PAIR || pairNumber > LAST_PAIR) {
            throw new IllegalArgumentException(
                    "Номер пары должен быть от " + FIRST_PAIR + " до " + LAST_PAIR + ": " + pairNumber);
        }
        this.pairNumber = pairNumber;
    }

    public LocalTime getStart() {
        return start;
    }

    public LocalTime getEnd() {
        return end;
    }

    /** Время меняется только парой, по той же причине, что и даты в Semester.setPeriod. */
    public void setTime(LocalTime start, LocalTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Время начала и конца пары обязательно");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Конец пары должен быть позже начала: " + start + "–" + end);
        }
        this.start = start;
        this.end = end;
    }

    /** Один и тот же слот сетки: тот же день и та же пара. */
    public boolean sameSlot(TimeSlot other) {
        return other != null && dayOfWeek == other.dayOfWeek && pairNumber == other.pairNumber;
    }

    @Override
    public String toString() {
        return dayOfWeek + ", " + pairNumber + " пара (" + start + "–" + end + ")";
    }
}
