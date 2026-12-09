package kz.ums.model;

import kz.ums.util.I18n;
import kz.ums.interfaces.Schedulable;

/**
 * Одно занятие в расписании: какой курс, кто ведёт, какой группе, где, когда и по каким неделям.
 * abstract: «просто занятия» не бывает — есть лекция, практика и лабораторная.
 * Общие поля и проверки здесь, а то, чем виды отличаются, — в абстрактных методах:
 * getType() и isRoomSuitable(...) у каждого подкласса свои (полиморфизм).
 */
public abstract class Lesson extends BaseEntity implements Schedulable {

    private Course course;
    private Long teacherId; // только id: Teacher — класс лидера, берём через TeacherProvider
    private StudentGroup group;
    private Room room;
    private TimeSlot timeSlot;
    private WeekParity weekParity;
    private Semester semester;

    /**
     * Поля присваиваются напрямую, а не через сеттеры: конструктор абстрактного класса
     * не должен вызывать методы, которые подкласс может переопределить.
     */
    protected Lesson(Course course, Long teacherId, StudentGroup group, Room room,
                     TimeSlot timeSlot, WeekParity weekParity, Semester semester) {
        this.course = requireNotNull(course, "Курс");
        this.teacherId = requireTeacherId(teacherId);
        this.group = requireNotNull(group, "Группа");
        this.room = requireNotNull(room, "Аудитория");
        this.timeSlot = requireNotNull(timeSlot, "Слот времени");
        this.weekParity = requireNotNull(weekParity, "Чётность недели");
        this.semester = requireNotNull(semester, "Семестр");
    }

    /**
     * Метод-фабрика: создаёт подкласс по виду занятия. Им пользуются LessonRepository
     * (вид читается из колонки type) и экран «Добавить занятие» (вид выбран в списке).
     * Простой switch, без рефлексии.
     */
    public static Lesson create(LessonType type, Course course, Long teacherId, StudentGroup group,
                                Room room, TimeSlot timeSlot, WeekParity weekParity, Semester semester) {
        if (type == null) {
            throw new IllegalArgumentException("Вид занятия обязателен");
        }
        return switch (type) {
            case LECTURE -> new LectureLesson(course, teacherId, group, room, timeSlot, weekParity, semester);
            case PRACTICE -> new PracticeLesson(course, teacherId, group, room, timeSlot, weekParity, semester);
            case LAB -> new LabLesson(course, teacherId, group, room, timeSlot, weekParity, semester);
        };
    }

    /** Вид занятия; у каждого подкласса свой. */
    public abstract LessonType getType();

    /**
     * Подходит ли аудитория для этого вида занятия.
     * groupSize нужен лекции: она может пройти в обычной аудитории, если группа там помещается.
     * Общая проверка вместимости для всех видов — в ConflictChecker (3Г).
     */
    public abstract boolean isRoomSuitable(Room room, int groupSize);

    /** Короткое описание для списков и журналов: одинаково для всех видов, отличается только подпись вида. */
    public String describe() {
        return I18n.format("lesson.describe", I18n.get("lesson.short." + getType()), course.getCode(), group.getCode(),
                room.toString(), I18n.get("day." + timeSlot.getDayOfWeek()), String.valueOf(timeSlot.getPairNumber()));
    }

    // ---------- Schedulable ----------

    @Override
    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    @Override
    public Room getRoom() {
        return room;
    }

    @Override
    public Long getTeacherId() {
        return teacherId;
    }

    @Override
    public Long getGroupId() {
        return group.getId();
    }

    @Override
    public WeekParity getWeekParity() {
        return weekParity;
    }

    // ---------- остальные геттеры и сеттеры ----------

    public Course getCourse() {
        return course;
    }

    public void setCourse(Course course) {
        this.course = requireNotNull(course, "Курс");
    }

    public void setTeacherId(Long teacherId) {
        this.teacherId = requireTeacherId(teacherId);
    }

    public StudentGroup getGroup() {
        return group;
    }

    public void setGroup(StudentGroup group) {
        this.group = requireNotNull(group, "Группа");
    }

    /** Перенос в другую аудиторию (3Г: ScheduleService.move). */
    public void setRoom(Room room) {
        this.room = requireNotNull(room, "Аудитория");
    }

    /** Перенос на другой слот (3Г: ScheduleService.move). */
    public void setTimeSlot(TimeSlot timeSlot) {
        this.timeSlot = requireNotNull(timeSlot, "Слот времени");
    }

    public void setWeekParity(WeekParity weekParity) {
        this.weekParity = requireNotNull(weekParity, "Чётность недели");
    }

    public Semester getSemester() {
        return semester;
    }

    public void setSemester(Semester semester) {
        this.semester = requireNotNull(semester, "Семестр");
    }

    @Override
    public String toString() {
        return describe();
    }

    private static <T> T requireNotNull(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " обязателен");
        }
        return value;
    }

    private static Long requireTeacherId(Long teacherId) {
        if (teacherId == null || teacherId <= 0) {
            throw new IllegalArgumentException("Нужен id преподавателя: " + teacherId);
        }
        return teacherId;
    }
}
