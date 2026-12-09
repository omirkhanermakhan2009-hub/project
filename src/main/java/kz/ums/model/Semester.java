package kz.ums.model;

import kz.ums.util.I18n;
import java.time.LocalDate;

/**
 * Семестр учебного года, например «2026-2027», семестр 1.
 */
public final class Semester extends BaseEntity {

    private String academicYear;
    private int number;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean current;

    public Semester(String academicYear, int number, LocalDate startDate, LocalDate endDate, boolean current) {
        setAcademicYear(academicYear);
        setNumber(number);
        setPeriod(startDate, endDate);
        this.current = current;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    /** Формат «2026-2027»: второй год ровно на единицу больше первого. */
    public void setAcademicYear(String academicYear) {
        if (academicYear == null || !academicYear.matches("\\d{4}-\\d{4}")) {
            throw new IllegalArgumentException("Учебный год должен иметь вид 2026-2027: " + academicYear);
        }
        int first = Integer.parseInt(academicYear.substring(0, 4));
        int second = Integer.parseInt(academicYear.substring(5));
        if (second != first + 1) {
            throw new IllegalArgumentException("Годы должны идти подряд: " + academicYear);
        }
        this.academicYear = academicYear;
    }

    public int getNumber() {
        return number;
    }

    /** 1 — осенний, 2 — весенний. */
    public void setNumber(int number) {
        if (number < 1 || number > 2) {
            throw new IllegalArgumentException("Номер семестра должен быть 1 или 2: " + number);
        }
        this.number = number;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    /**
     * Даты меняются только парой: если бы были отдельные сеттеры,
     * то при переносе семестра объект на миг стал бы некорректным (конец раньше начала).
     */
    public void setPeriod(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Даты начала и конца семестра обязательны");
        }
        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("Конец семестра должен быть позже начала");
        }
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public boolean isCurrent() {
        return current;
    }

    public void setCurrent(boolean current) {
        this.current = current;
    }

    /** Попадает ли дата внутрь семестра (границы включительно). */
    public boolean contains(LocalDate date) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    @Override
    public String toString() {
        return I18n.format("semester.name", academicYear, String.valueOf(number));
    }
}
