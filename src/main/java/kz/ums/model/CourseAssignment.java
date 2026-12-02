package kz.ums.model;

/**
 * Учебная нагрузка: какой преподаватель, какой группе, по какому курсу,
 * в каком семестре и сколько пар в неделю каждого типа должен провести.
 * Из этих записей потом строится расписание (3Г, 3Д) и отчёт о нагрузке (3Е).
 */
public final class CourseAssignment extends BaseEntity {

    private Course course;
    private StudentGroup group;
    private Long teacherId; // храним только id: класс Teacher — зона лидера
    private Semester semester;
    private int lecturePairs;
    private int practicePairs;
    private int labPairs;

    public CourseAssignment(Course course, StudentGroup group, Long teacherId, Semester semester,
                            int lecturePairs, int practicePairs, int labPairs) {
        setCourse(course);
        setGroup(group);
        setTeacherId(teacherId);
        setSemester(semester);
        setPairs(lecturePairs, practicePairs, labPairs);
    }

    public Course getCourse() {
        return course;
    }

    public void setCourse(Course course) {
        this.course = requireNotNull(course, "Курс");
    }

    public StudentGroup getGroup() {
        return group;
    }

    public void setGroup(StudentGroup group) {
        this.group = requireNotNull(group, "Группа");
    }

    public Long getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(Long teacherId) {
        if (teacherId == null || teacherId <= 0) {
            throw new IllegalArgumentException("Нужен id преподавателя: " + teacherId);
        }
        this.teacherId = teacherId;
    }

    public Semester getSemester() {
        return semester;
    }

    public void setSemester(Semester semester) {
        this.semester = requireNotNull(semester, "Семестр");
    }

    public int getLecturePairs() {
        return lecturePairs;
    }

    public int getPracticePairs() {
        return practicePairs;
    }

    public int getLabPairs() {
        return labPairs;
    }

    /**
     * Пары задаются вместе: каждое число не меньше 0, а в сумме хотя бы одна пара,
     * иначе нагрузка ничего не значит.
     */
    public void setPairs(int lecturePairs, int practicePairs, int labPairs) {
        if (lecturePairs < 0 || practicePairs < 0 || labPairs < 0) {
            throw new IllegalArgumentException("Количество пар не может быть отрицательным");
        }
        if (lecturePairs + practicePairs + labPairs == 0) {
            throw new IllegalArgumentException("В нагрузке должна быть хотя бы одна пара");
        }
        this.lecturePairs = lecturePairs;
        this.practicePairs = practicePairs;
        this.labPairs = labPairs;
    }

    /** Всего пар в неделю. */
    public int getTotalPairs() {
        return lecturePairs + practicePairs + labPairs;
    }

    @Override
    public String toString() {
        return course.getCode() + " / " + group.getCode() + " / " + getTotalPairs() + " пар";
    }

    private static <T> T requireNotNull(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " обязателен");
        }
        return value;
    }
}
