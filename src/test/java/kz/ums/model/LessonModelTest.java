package kz.ums.model;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Иерархия занятий без базы данных: полиморфизм isRoomSuitable, overlaps, фабрика. */
class LessonModelTest {

    private final Course course = new Course("CS101", "Бағдарламалау", "Программирование", 5, 30, 15, 15, "ИТ");
    private final StudentGroup group = new StudentGroup("SE-2401", "ПИ", 2024, null);
    private final Semester semester = new Semester("2026-2027", 1,
            LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 25), true);

    private final Room lectureHall = new Room("101", "A", 120, RoomType.LECTURE, "");
    private final Room smallLectureHall = new Room("102", "A", 20, RoomType.LECTURE, "");
    private final Room computerRoom = new Room("204", "A", 25, RoomType.COMPUTER, "25 ПК");
    private final Room lab = new Room("12", "B", 15, RoomType.LAB, "");

    private TimeSlot slot(DayOfWeek day, int pair) {
        return new TimeSlot(day, pair, LocalTime.of(8, 0), LocalTime.of(9, 30));
    }

    private Lesson lesson(LessonType type, Room room, TimeSlot slot, WeekParity parity) {
        return Lesson.create(type, course, 1L, group, room, slot, parity, semester);
    }

    @Test
    void factoryCreatesSubclassByType() {
        TimeSlot mon1 = slot(DayOfWeek.MONDAY, 1);
        assertInstanceOf(LectureLesson.class, lesson(LessonType.LECTURE, lectureHall, mon1, WeekParity.ALL));
        assertInstanceOf(PracticeLesson.class, lesson(LessonType.PRACTICE, lectureHall, mon1, WeekParity.ALL));
        assertInstanceOf(LabLesson.class, lesson(LessonType.LAB, lab, mon1, WeekParity.ALL));
    }

    @Test
    void lectureRoomRules() {
        Lesson lecture = lesson(LessonType.LECTURE, lectureHall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL);
        assertTrue(lecture.isRoomSuitable(lectureHall, 30));
        assertTrue(lecture.isRoomSuitable(smallLectureHall, 30), "лекционная подходит по типу, места проверит ConflictChecker");
        assertTrue(lecture.isRoomSuitable(computerRoom, 25), "обычная аудитория, если группа помещается");
        assertFalse(lecture.isRoomSuitable(computerRoom, 26));
        assertFalse(lecture.isRoomSuitable(lab, 10), "в лаборатории лекций нет");
    }

    @Test
    void practiceAnyRoomExceptLab() {
        Lesson practice = lesson(LessonType.PRACTICE, computerRoom, slot(DayOfWeek.MONDAY, 2), WeekParity.ALL);
        assertTrue(practice.isRoomSuitable(lectureHall, 30));
        assertTrue(practice.isRoomSuitable(computerRoom, 30));
        assertFalse(practice.isRoomSuitable(lab, 10));
    }

    @Test
    void labOnlyComputerOrLab() {
        Lesson labLesson = lesson(LessonType.LAB, lab, slot(DayOfWeek.MONDAY, 3), WeekParity.ODD);
        assertTrue(labLesson.isRoomSuitable(lab, 10));
        assertTrue(labLesson.isRoomSuitable(computerRoom, 10));
        assertFalse(labLesson.isRoomSuitable(lectureHall, 10));
    }

    @Test
    void overlapsDependsOnSlotAndParity() {
        TimeSlot mon1 = slot(DayOfWeek.MONDAY, 1);
        Lesson all = lesson(LessonType.LECTURE, lectureHall, mon1, WeekParity.ALL);
        Lesson odd = lesson(LessonType.PRACTICE, lectureHall, slot(DayOfWeek.MONDAY, 1), WeekParity.ODD);
        Lesson even = lesson(LessonType.PRACTICE, lectureHall, slot(DayOfWeek.MONDAY, 1), WeekParity.EVEN);
        Lesson otherSlot = lesson(LessonType.PRACTICE, lectureHall, slot(DayOfWeek.MONDAY, 2), WeekParity.ALL);

        assertTrue(all.overlaps(odd), "ALL пересекается с ODD");
        assertTrue(even.overlaps(all), "и с EVEN, в любом порядке");
        assertTrue(odd.overlaps(odd));
        assertFalse(odd.overlaps(even), "ODD и EVEN никогда не встречаются");
        assertFalse(all.overlaps(otherSlot), "другая пара — не пересекается");
        assertFalse(all.overlaps(null));
    }

    @Test
    void oneLoopOverDifferentLessonTypes() {
        List<Lesson> week = new ArrayList<>();
        week.add(lesson(LessonType.LECTURE, lectureHall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        week.add(lesson(LessonType.PRACTICE, computerRoom, slot(DayOfWeek.TUESDAY, 2), WeekParity.ALL));
        week.add(lesson(LessonType.LAB, lab, slot(DayOfWeek.WEDNESDAY, 3), WeekParity.EVEN));

        List<String> labels = new ArrayList<>();
        int suitable = 0;
        for (Lesson l : week) {                    // один цикл, у каждого объекта свои методы
            labels.add(l.describe().substring(0, l.describe().indexOf(' ')));
            if (l.isRoomSuitable(l.getRoom(), 15)) {
                suitable++;
            }
        }
        assertEquals(List.of("ЛЕК", "ПР", "ЛАБ"), labels);
        assertEquals(3, suitable);
    }

    @Test
    void lessonNeedsAllPartsAndRealTeacher() {
        TimeSlot mon1 = slot(DayOfWeek.MONDAY, 1);
        assertThrows(IllegalArgumentException.class,
                () -> new LectureLesson(course, 1L, group, null, mon1, WeekParity.ALL, semester));
        assertThrows(IllegalArgumentException.class,
                () -> new LectureLesson(course, 0L, group, lectureHall, mon1, WeekParity.ALL, semester));
        assertThrows(IllegalArgumentException.class,
                () -> Lesson.create(null, course, 1L, group, lectureHall, mon1, WeekParity.ALL, semester));
    }
}
