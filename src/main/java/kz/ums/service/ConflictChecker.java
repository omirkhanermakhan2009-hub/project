package kz.ums.service;

import kz.ums.interfaces.StudentProvider;
import kz.ums.model.Conflict;
import kz.ums.model.Lesson;
import kz.ums.model.Room;
import kz.ums.model.Student;
import kz.ums.model.StudentStatus;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Проверяет, можно ли поставить занятие. Ничего не сохраняет и не бросает:
 * возвращает СПИСОК всех конфликтов, а решает, что с ним делать, ScheduleService.
 * Работает только через интерфейсы: Schedulable.overlaps и StudentProvider (студенты — модуль лидера).
 */
public class ConflictChecker {

    private final StudentProvider students;

    public ConflictChecker(StudentProvider students) {
        this.students = students;
    }

    /**
     * @param candidate занятие, которое хотим поставить (или новое положение переносимого занятия)
     * @param existing  уже стоящие занятия; занятия других семестров и само candidate (при переносе) пропускаются
     */
    public List<Conflict> check(Lesson candidate, List<Lesson> existing) {
        // Слоты сравниваются по id (equals из BaseEntity). Слот без id не совпал бы ни с одним
        // и конфликты молча пропали бы — поэтому такой слот сразу отклоняем.
        if (candidate.getTimeSlot().getId() == null) {
            throw new IllegalArgumentException("Слот должен быть взят из сетки расписания (с id)");
        }
        List<Conflict> conflicts = new ArrayList<>();

        // 1. Время. Смотрим только занятия в том же слоте — их быстро достаём из Map.
        Map<TimeSlot, List<Lesson>> bySlot = indexBySlot(existing);
        for (Lesson other : bySlot.getOrDefault(candidate.getTimeSlot(), List.of())) {
            if (isSameLesson(candidate, other) || !sameSemester(candidate, other) || !candidate.overlaps(other)) {
                continue;
            }
            String when = " (" + parityText(other.getWeekParity()) + "): " + other.describe();
            if (sameId(candidate.getRoom().getId(), other.getRoom().getId())) {
                conflicts.add(new Conflict(Conflict.Type.ROOM_BUSY,
                        "Аудитория " + candidate.getRoom() + " занята" + when, other));
            }
            if (sameId(candidate.getTeacherId(), other.getTeacherId())) {
                conflicts.add(new Conflict(Conflict.Type.TEACHER_BUSY,
                        "Преподаватель уже ведёт занятие" + when, other));
            }
            if (sameId(candidate.getGroupId(), other.getGroupId())) {
                conflicts.add(new Conflict(Conflict.Type.GROUP_BUSY,
                        "У группы " + candidate.getGroup().getCode() + " уже есть занятие" + when, other));
            }
        }

        // 2. Аудитория: подходит ли по виду занятия и хватает ли мест.
        Room room = candidate.getRoom();
        int size = groupSize(candidate.getGroupId());
        if (!candidate.isRoomSuitable(room, size)) {
            conflicts.add(new Conflict(Conflict.Type.ROOM_UNSUITABLE,
                    "Аудитория " + room + " (" + room.getType() + ") не подходит для занятия «"
                            + candidate.getType().getShortLabel() + "»", null));
        }
        if (!room.fits(size)) {
            conflicts.add(new Conflict(Conflict.Type.ROOM_CAPACITY,
                    "В группе " + candidate.getGroup().getCode() + " " + size + " студентов, а в аудитории "
                            + room + " " + room.getCapacity() + " мест", null));
        }
        return conflicts;
    }

    /** Размер группы — только студенты, которые учатся (не в академе, не отчислены, не выпустились). */
    public int groupSize(Long groupId) {
        int count = 0;
        for (Student s : students.findByGroup(groupId)) {
            if (s.getStatus() == StudentStatus.ACTIVE) {
                count++;
            }
        }
        return count;
    }

    /** Map «слот → занятия в нём»: при проверке смотрим одну корзину, а не весь список. */
    static Map<TimeSlot, List<Lesson>> indexBySlot(List<Lesson> lessons) {
        Map<TimeSlot, List<Lesson>> map = new HashMap<>();
        for (Lesson l : lessons) {
            map.computeIfAbsent(l.getTimeSlot(), slot -> new ArrayList<>()).add(l);
        }
        return map;
    }

    /** При переносе занятие сравнивается со старой копией самого себя — это не конфликт. */
    private static boolean isSameLesson(Lesson a, Lesson b) {
        return a.getId() != null && a.getId().equals(b.getId());
    }

    private static boolean sameSemester(Lesson a, Lesson b) {
        return sameId(a.getSemester().getId(), b.getSemester().getId());
    }

    /** Сравнение id через equals: Long — объект, а == сравнивает ссылки и ломается на числах больше 127. */
    private static boolean sameId(Long a, Long b) {
        return a != null && a.equals(b);
    }

    private static String parityText(WeekParity parity) {
        return switch (parity) {
            case ALL -> "каждую неделю";
            case ODD -> "нечётные недели";
            case EVEN -> "чётные недели";
        };
    }
}
