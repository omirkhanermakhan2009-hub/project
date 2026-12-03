package kz.ums.model;

import kz.ums.interfaces.Gradable;
import kz.ums.interfaces.GradeProvider;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Студент. Оценки и GPA берёт у GradeProvider; формулы GPA здесь нет. */
public class Student extends Person implements Gradable {

    private Long groupId;
    private StudentStatus status = StudentStatus.ACTIVE;
    private String statusReason;
    private LocalDate enrolledOn;

    /** Источник оценок. Не хранится в базе, подставляется сервисом. */
    private GradeProvider gradeProvider;

    public Student() {
    }

    public Student(String lastName, String firstName, String middleName, String iin, Long groupId) {
        super(lastName, firstName, middleName, iin);
        this.groupId = groupId;
    }

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }

    @Override
    public String describe() {
        return "Студент " + getShortName() + ", ИИН " + getIin() + ", статус " + status;
    }

    @Override
    public BigDecimal getGpa() {
        return gradeProvider == null ? new BigDecimal("0.00") : gradeProvider.gpaOf(getId());
    }

    @Override
    public List<Grade> getGrades() {
        return gradeProvider == null ? List.of() : gradeProvider.findByStudent(getId());
    }

    public void setGradeProvider(GradeProvider gradeProvider) { this.gradeProvider = gradeProvider; }

    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }

    public StudentStatus getStatus() { return status; }

    public void setStatus(StudentStatus status) {
        if (status == null) {
            throw new IllegalArgumentException(kz.ums.util.I18n.get("err.student.status"));
        }
        this.status = status;
    }

    /** Причина смены статуса (обязательна при отчислении). */
    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }

    public LocalDate getEnrolledOn() { return enrolledOn; }
    public void setEnrolledOn(LocalDate enrolledOn) { this.enrolledOn = enrolledOn; }
}
