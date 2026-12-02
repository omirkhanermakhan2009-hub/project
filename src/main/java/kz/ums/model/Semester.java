package kz.ums.model;

import java.time.LocalDate;

/** Семестр. Полную модель делает владелец справочников. */
public class Semester extends BaseEntity {

    private String academicYear;
    private int number;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean current;

    public Semester() {
    }

    public Semester(String academicYear, int number, LocalDate startDate, LocalDate endDate, boolean current) {
        this.academicYear = academicYear;
        this.number = number;
        this.startDate = startDate;
        this.endDate = endDate;
        this.current = current;
    }

    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String academicYear) { this.academicYear = academicYear; }

    public int getNumber() { return number; }
    public void setNumber(int number) { this.number = number; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public boolean isCurrent() { return current; }
    public void setCurrent(boolean current) { this.current = current; }
}
