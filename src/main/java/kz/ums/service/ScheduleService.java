package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.RoomCapacityException;
import kz.ums.exception.ScheduleConflictException;
import kz.ums.exception.UmsException;
import kz.ums.interfaces.StudentProvider;
import kz.ums.model.Conflict;
import kz.ums.model.Lesson;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.Room;
import kz.ums.model.Student;
import kz.ums.model.TimeSlot;
import kz.ums.model.User;
import kz.ums.repository.LessonRepository;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Расписание: поставить, перенести, убрать занятие и показать расписание по дням.
 * Проверку конфликтов делает ConflictChecker, сохранение — LessonRepository; здесь — правила и права.
 * Обе зависимости приходят в конструктор: в тестах их можно подменить.
 */
public class ScheduleService {

    /** Сортировка списка занятий. */
    public enum SortField { DAY_AND_PAIR, ROOM }

    /** По дню, потом по паре — порядок сетки. */
    static final Comparator<Lesson> BY_DAY_AND_PAIR = Comparator
            .comparing((Lesson l) -> l.getTimeSlot().getDayOfWeek())
            .thenComparingInt(l -> l.getTimeSlot().getPairNumber());

    private final LessonRepository lessons;
    private final ConflictChecker checker;
    private final StudentProvider students;

    public ScheduleService(LessonRepository lessons, ConflictChecker checker, StudentProvider students) {
        this.lessons = lessons;
        this.checker = checker;
        this.students = students;
    }

    // ---------- изменение (только ADMIN) ----------

    /** Только проверить, без сохранения: экран подсвечивает конфликты до нажатия «Сохранить». */
    public List<Conflict> check(Lesson lesson) {
        AccessPolicy.require(Permission.MANAGE_SCHEDULE);
        return checker.check(lesson, lessons.findBySemester(lesson.getSemester().getId()));
    }

    /**
     * Поставить занятие в расписание.
     *
     * @throws ScheduleConflictException есть конфликты по времени или аудитория не подходит (список внутри)
     * @throws RoomCapacityException     время свободно, но группа не помещается
     */
    public Lesson place(Lesson lesson) throws UmsException {
        AccessPolicy.require(Permission.MANAGE_SCHEDULE);
        if (lesson.getId() != null) {
            throw new IllegalArgumentException("Занятие уже в расписании, используйте move");
        }
        requireNoConflicts(lesson);
        return lessons.save(lesson);
    }

    /** Перенести занятие в другой слот и/или аудиторию. Со своим старым местом оно не конфликтует. */
    public Lesson move(Long lessonId, TimeSlot newSlot, Room newRoom) throws UmsException {
        AccessPolicy.require(Permission.MANAGE_SCHEDULE);
        Lesson lesson = lessons.findById(lessonId)
                .orElseThrow(() -> new IllegalArgumentException("Занятие с id " + lessonId + " не найдено"));
        lesson.setTimeSlot(newSlot);
        lesson.setRoom(newRoom);
        requireNoConflicts(lesson);
        lessons.update(lesson);
        return lesson;
    }

    public void remove(Long lessonId) {
        AccessPolicy.require(Permission.MANAGE_SCHEDULE);
        lessons.delete(lessonId);
    }

    private void requireNoConflicts(Lesson lesson) throws ScheduleConflictException {
        List<Conflict> conflicts = check(lesson);
        if (conflicts.isEmpty()) {
            return;
        }
        // единственная проблема — вместимость: отдельное исключение с числами
        if (conflicts.size() == 1 && conflicts.get(0).getType() == Conflict.Type.ROOM_CAPACITY) {
            throw new RoomCapacityException(conflicts.get(0),
                    checker.groupSize(lesson.getGroupId()), lesson.getRoom().getCapacity());
        }
        throw new ScheduleConflictException(conflicts);
    }

    // ---------- просмотр ----------

    /** Расписание группы по дням. STUDENT видит только свою группу, TEACHER — только своё (lessonsForTeacher). */
    public Map<DayOfWeek, List<Lesson>> lessonsForGroup(Long groupId, Long semesterId) {
        AccessPolicy.require(Permission.VIEW_SCHEDULE);
        Role role = SessionContext.getInstance().getRole();
        if (role == Role.TEACHER) {
            throw new AccessDeniedException("Преподаватель видит только своё расписание");
        }
        if (role == Role.STUDENT && !groupId.equals(ownGroupId())) {
            throw new AccessDeniedException("Студент видит только расписание своей группы");
        }
        return byDay(lessons.findByGroup(groupId, semesterId));
    }

    public Map<DayOfWeek, List<Lesson>> lessonsForTeacher(Long teacherId, Long semesterId) {
        AccessPolicy.require(Permission.VIEW_SCHEDULE);
        Role role = SessionContext.getInstance().getRole();
        if (role == Role.STUDENT) {
            throw new AccessDeniedException("Студент видит только расписание своей группы");
        }
        if (role == Role.TEACHER && !teacherId.equals(currentUser().getPersonId())) {
            throw new AccessDeniedException("Преподаватель видит только своё расписание");
        }
        return byDay(lessons.findByTeacher(teacherId, semesterId));
    }

    /** Занятость аудитории — только для ADMIN (он распределяет аудитории). */
    public Map<DayOfWeek, List<Lesson>> lessonsForRoom(Long roomId, Long semesterId) {
        AccessPolicy.require(Permission.MANAGE_SCHEDULE);
        return byDay(lessons.findByRoom(roomId, semesterId));
    }

    /** Расписание вошедшего пользователя: студенту — его группы, преподавателю — его занятия. */
    public Map<DayOfWeek, List<Lesson>> mySchedule(Long semesterId) {
        AccessPolicy.require(Permission.VIEW_SCHEDULE);
        Role role = SessionContext.getInstance().getRole();
        if (role == Role.STUDENT) {
            return byDay(lessons.findByGroup(ownGroupId(), semesterId));
        }
        if (role == Role.TEACHER) {
            return byDay(lessons.findByTeacher(currentUser().getPersonId(), semesterId));
        }
        throw new IllegalStateException("У администратора нет личного расписания — выберите группу");
    }

    // ---------- поиск и сортировка (требование 14) ----------

    /** Занятия семестра с фильтрами; null в фильтре — «любой». Только ADMIN. */
    public List<Lesson> search(Long semesterId, Long courseId, Long teacherId, Long roomId) {
        AccessPolicy.require(Permission.MANAGE_SCHEDULE);
        List<Lesson> result = new ArrayList<>();
        for (Lesson l : lessons.findBySemester(semesterId)) {
            if ((courseId == null || courseId.equals(l.getCourse().getId()))
                    && (teacherId == null || teacherId.equals(l.getTeacherId()))
                    && (roomId == null || roomId.equals(l.getRoom().getId()))) {
                result.add(l);
            }
        }
        return result;
    }

    /** ROOM — по корпусу, затем по номеру: удобно обойти аудитории корпус за корпусом. */
    public static List<Lesson> sort(List<Lesson> list, SortField field) {
        Comparator<Lesson> comparator = switch (field) {
            case DAY_AND_PAIR -> BY_DAY_AND_PAIR;
            case ROOM -> Comparator.comparing((Lesson l) -> l.getRoom().getBuilding())
                    .thenComparing(l -> l.getRoom().getNumber())
                    .thenComparing(BY_DAY_AND_PAIR);
        };
        List<Lesson> result = new ArrayList<>(list);
        result.sort(comparator);
        return result;
    }

    /**
     * Раскладывает занятия по дням. TreeMap держит дни по порядку (понедельник первым),
     * внутри дня — по номеру пары.
     */
    static Map<DayOfWeek, List<Lesson>> byDay(List<Lesson> list) {
        Map<DayOfWeek, List<Lesson>> days = new TreeMap<>();
        for (Lesson l : sort(list, SortField.DAY_AND_PAIR)) {
            days.computeIfAbsent(l.getTimeSlot().getDayOfWeek(), d -> new ArrayList<>()).add(l);
        }
        return days;
    }

    private User currentUser() {
        return SessionContext.getInstance().getCurrentUser();
    }

    /** Группа вошедшего студента: User.personId → Student через интерфейс лидера. */
    private Long ownGroupId() {
        Long studentId = currentUser().getPersonId();
        Student me = students.findById(studentId)
                .orElseThrow(() -> new AccessDeniedException("Студент не найден"));
        if (me.getGroupId() == null) {
            throw new AccessDeniedException("Студент не прикреплён к группе");
        }
        return me.getGroupId();
    }
}
