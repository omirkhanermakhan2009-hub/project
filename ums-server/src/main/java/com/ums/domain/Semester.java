package com.ums.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "semesters")
public class Semester extends BaseEntity {

    private String academicYear;
    private Integer term;
    private LocalDate startDate;
    private LocalDate endDate;

    protected Semester() {
    }

    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String academicYear) { this.academicYear = academicYear; }
    public Integer getTerm() { return term; }
    public void setTerm(Integer term) { this.term = term; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}
