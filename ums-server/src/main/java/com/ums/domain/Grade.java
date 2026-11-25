package com.ums.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Оценка студента по пәну у группы. Уникальна по (student, offering). Денежные и оценочные значения — BigDecimal. */
@Entity
@Table(name = "grades")
public class Grade extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offering_id")
    private CourseOffering offering;
    private BigDecimal rk1;
    private BigDecimal rk2;
    private BigDecimal exam;
    private BigDecimal total;
    private String letter;
    private BigDecimal points;
    private Boolean closed = false;

    protected Grade() {
    }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }
    public CourseOffering getOffering() { return offering; }
    public void setOffering(CourseOffering offering) { this.offering = offering; }
    public BigDecimal getRk1() { return rk1; }
    public void setRk1(BigDecimal rk1) { this.rk1 = rk1; }
    public BigDecimal getRk2() { return rk2; }
    public void setRk2(BigDecimal rk2) { this.rk2 = rk2; }
    public BigDecimal getExam() { return exam; }
    public void setExam(BigDecimal exam) { this.exam = exam; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public String getLetter() { return letter; }
    public void setLetter(String letter) { this.letter = letter; }
    public BigDecimal getPoints() { return points; }
    public void setPoints(BigDecimal points) { this.points = points; }
    public Boolean getClosed() { return closed; }
    public void setClosed(Boolean closed) { this.closed = closed; }
}
