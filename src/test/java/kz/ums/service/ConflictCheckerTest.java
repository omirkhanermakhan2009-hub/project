package kz.ums.service;

import kz.ums.interfaces.StudentProvider;
import kz.ums.model.Conflict;
import kz.ums.model.Course;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.model.StudentStatus;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ConflictChecker без базы: объекты собираются в памяти с id, как будто их прочитали из базы.
 * Группа 1 — 20 учащихся и 2 в академическом отпуске; группа 2 — 30 учащихся.
 */
class ConflictCheckerTest {

    /** Заглушка вместо StudentService лидера. */
    private static final StudentProvider STUDENTS = new StudentProvider() {
        @Override
        public List<Student> findAll() {
            return List.of();
        }

        @Override
        public Optional<Student> findById(Long id) {
            return Optional.empty();
        }

        @Override
        public List<Student> findByGroup(Long groupId) {
            List<Student> list = new ArrayList<>();
            int active = groupId == 1L ? 20 : 30;
            for (int i = 0; i < active; i++) {
                list.add(new Student());
            }
            if (groupId == 1L) {
                for (int i = 0; i < 2; i++) {
                    Student onLeave = new Student();
                    onLeave.setStatus(StudentStatus.ACADEMIC_LEAVE);
                    list.add(onLeave);
                }
            }
            return list;
        }

        @Override
        public void assignToGroup(Long studentId, Long groupId) {
        }
    };

    private final ConflictChecker checker = new ConflictChecker(STUDENTS);

    private final Course course = withId(new Course("CS101", "А", "А", 5, 30, 15, 15, "ИТ"), 1);
    private final StudentGroup g1 = withId(new StudentGroup("SE-2401", "ПИ", 2024, null), 1);
    private final StudentGroup g2 = withId(new StudentGroup("SE-2402", "ПИ", 2024, null), 2);
    private final Semester fall = withId(new Semester("2026-2027", 1,
            LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 25), true), 1);
    private final Semester spring = withId(new Semester("2026-2027", 2,
            LocalDate.of(2027, 1, 20), LocalDate.of(2027, 5, 30), false), 2);
    private final Room hall = withId(new Room("101", "A", 100, RoomType.LECTURE, ""), 1);
    private final Room hall2 = withId(new Room("102", "A", 100, RoomType.LECTURE, ""), 2);
    private final Room computer = withId(new Room("204", "A", 25, RoomType.COMPUTER, ""), 3);
    private final TimeSlot mon1 = slot(1, DayOfWeek.MONDAY, 1);
    private final TimeSlot mon2 = slot(2, DayOfWeek.MONDAY, 2);

    private static <T extends kz.ums.model.BaseEntity> T withId(T entity, long id) {
        entity.setId(id);
        return entity;
    }

    private static TimeSlot slot(long id, DayOfWeek day, int pair) {
        return withId(new TimeSlot(day, pair, LocalTime.of(8, 0), LocalTime.of(9, 30)), id);
    }

    private Lesson lesson(LessonType type, long teacher, StudentGroup group, Room room, TimeSlot slot,
                          WeekParity parity) {
        return Lesson.create(type, course, teacher, group, room, slot, parity, fall);
    }

    /** Уже стоящее занятие: лекция преподавателя 1 у группы 1 в A-101, пн 1 пара, каждую неделю. */
    private List<Lesson> existing(WeekParity parity) {
        Lesson l = lesson(LessonType.LECTURE, 1, g1, hall, mon1, parity);
        l.setId(100L);
        return List.of(l);
    }

    private List<Conflict.Type> types(List<Conflict> conflicts) {
        return conflicts.stream().map(Conflict::getType).toList();
    }

    @Test
    void roomBusy() {
        // другой объект слота с тем же id — Map находит его по equals из BaseEntity
        Lesson candidate = lesson(LessonType.LECTURE, 2, g2, hall, slot(1, DayOfWeek.MONDAY, 1), WeekParity.ALL);
        List<Conflict> conflicts = checker.check(candidate, existing(WeekParity.ALL));
        assertEquals(List.of(Conflict.Type.ROOM_BUSY), types(conflicts));
        assertEquals(100L, conflicts.get(0).getBlocking().getId());
    }

    @Test
    void teacherBusy() {
        Lesson candidate = lesson(LessonType.LECTURE, 1, g2, hall2, mon1, WeekParity.ALL);
        assertEquals(List.of(Conflict.Type.TEACHER_BUSY), types(checker.check(candidate, existing(WeekParity.ALL))));
    }

    @Test
    void groupBusy() {
        Lesson candidate = lesson(LessonType.LECTURE, 2, g1, hall2, mon1, WeekParity.ALL);
        assertEquals(List.of(Conflict.Type.GROUP_BUSY), types(checker.check(candidate, existing(WeekParity.ALL))));
    }

    @Test
    void allAgainstOddIsConflict() {
        Lesson everyWeek = lesson(LessonType.LECTURE, 2, g2, hall, mon1, WeekParity.ALL);
        assertEquals(List.of(Conflict.Type.ROOM_BUSY), types(checker.check(everyWeek, existing(WeekParity.ODD))));
    }

    @Test
    void oddAgainstEvenIsNotConflict() {
        // тот же преподаватель, та же группа, та же аудитория — но недели разные
        Lesson evenWeeks = lesson(LessonType.LECTURE, 1, g1, hall, mon1, WeekParity.EVEN);
        assertTrue(checker.check(evenWeeks, existing(WeekParity.ODD)).isEmpty());
    }

    @Test
    void severalConflictsAtOnce() {
        Lesson same = lesson(LessonType.LECTURE, 1, g1, hall, mon1, WeekParity.ALL);
        assertEquals(List.of(Conflict.Type.ROOM_BUSY, Conflict.Type.TEACHER_BUSY, Conflict.Type.GROUP_BUSY),
                types(checker.check(same, existing(WeekParity.ALL))));
    }

    @Test
    void movingLessonDoesNotConflictWithItself() {
        Lesson moved = lesson(LessonType.LECTURE, 1, g1, hall, mon1, WeekParity.ALL);
        moved.setId(100L); // то же занятие, что в existing
        assertTrue(checker.check(moved, existing(WeekParity.ALL)).isEmpty());
    }

    @Test
    void capacityCountsOnlyActiveStudents() {
        Lesson big = lesson(LessonType.PRACTICE, 2, g2, computer, mon2, WeekParity.ALL);      // 30 > 25
        List<Conflict> conflicts = checker.check(big, List.of());
        assertEquals(List.of(Conflict.Type.ROOM_CAPACITY), types(conflicts));
        assertTrue(conflicts.get(0).getMessage().contains("30"));

        Lesson small = lesson(LessonType.PRACTICE, 2, g1, computer, mon2, WeekParity.ALL);    // 20 учатся, 2 в академе
        assertTrue(checker.check(small, List.of()).isEmpty());
        assertEquals(20, checker.groupSize(1L));
    }

    @Test
    void labInLectureHallIsUnsuitable() {
        Lesson lab = lesson(LessonType.LAB, 2, g1, hall, mon2, WeekParity.ALL);
        assertEquals(List.of(Conflict.Type.ROOM_UNSUITABLE), types(checker.check(lab, List.of())));
    }

    @Test
    void otherSemesterDoesNotConflict() {
        Lesson springLesson = Lesson.create(LessonType.LECTURE, course, 1L, g1, hall, mon1, WeekParity.ALL, spring);
        assertTrue(checker.check(springLesson, existing(WeekParity.ALL)).isEmpty());
    }

    @Test
    void slotWithoutIdIsRejected() {
        TimeSlot unsaved = new TimeSlot(DayOfWeek.MONDAY, 1, LocalTime.of(8, 0), LocalTime.of(9, 30));
        Lesson candidate = lesson(LessonType.LECTURE, 2, g2, hall, unsaved, WeekParity.ALL);
        assertThrows(IllegalArgumentException.class, () -> checker.check(candidate, existing(WeekParity.ALL)));
    }

    @Test
    void indexBySlotGroupsLessonsInOneBucket() {
        Lesson a = lesson(LessonType.LECTURE, 1, g1, hall, mon1, WeekParity.ODD);
        Lesson b = lesson(LessonType.LECTURE, 2, g2, hall2, slot(1, DayOfWeek.MONDAY, 1), WeekParity.EVEN);
        Lesson c = lesson(LessonType.LECTURE, 3, g2, hall2, mon2, WeekParity.ALL);
        var map = ConflictChecker.indexBySlot(List.of(a, b, c));
        assertEquals(2, map.size());
        assertEquals(2, map.get(mon1).size());
        assertSame(c, map.get(mon2).get(0));
    }
}
