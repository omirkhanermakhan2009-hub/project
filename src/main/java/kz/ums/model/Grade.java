package kz.ums.model;

/** Оценка студента по курсу за семестр: РК1, РК2, экзамен (null = ещё не выставлено). */
public class Grade extends BaseEntity {

    private Long studentId;
    private Long courseId;
    private Long semesterId;
    private Integer rk1;
    private Integer rk2;
    private Integer exam;

    public Grade() {
    }

    public Grade(Long studentId, Long courseId, Long semesterId, Integer rk1, Integer rk2, Integer exam) {
        this.studentId = studentId;
        this.courseId = courseId;
        this.semesterId = semesterId;
        this.rk1 = rk1;
        this.rk2 = rk2;
        this.exam = exam;
    }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }

    public Long getSemesterId() { return semesterId; }
    public void setSemesterId(Long semesterId) { this.semesterId = semesterId; }

    public Integer getRk1() { return rk1; }
    public void setRk1(Integer rk1) { this.rk1 = rk1; }

    public Integer getRk2() { return rk2; }
    public void setRk2(Integer rk2) { this.rk2 = rk2; }

    public Integer getExam() { return exam; }
    public void setExam(Integer exam) { this.exam = exam; }
}
