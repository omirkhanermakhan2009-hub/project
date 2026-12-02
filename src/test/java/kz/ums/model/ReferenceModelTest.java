package kz.ums.model;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Проверки инкапсуляции: некорректный объект справочника создать нельзя.
 * Все данные вымышленные.
 */
class ReferenceModelTest {

    private Course demoCourse() {
        return new Course("cs101", "Бағдарламалау негіздері", "Основы программирования", 5, 30, 15, 15, "ИТ");
    }

    private StudentGroup demoGroup() {
        return new StudentGroup("se-2401", "Программная инженерия", 2024, null);
    }

    private Semester demoSemester() {
        return new Semester("2026-2027", 1, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 25), true);
    }

    // ---------- Course ----------

    @Test
    void courseNormalizesCodeAndCountsHours() {
        Course course = demoCourse();
        assertEquals("CS101", course.getCode());
        assertEquals(60, course.getTotalHours());
    }

    @Test
    void courseRejectsCreditsOutsideRange() {
        assertThrows(IllegalArgumentException.class,
                () -> new Course("CS102", "Атауы", "Название", 0, 30, 0, 0, "ИТ"));
        assertThrows(IllegalArgumentException.class,
                () -> new Course("CS102", "Атауы", "Название", 11, 30, 0, 0, "ИТ"));
    }

    @Test
    void courseRejectsBlankNameAndNegativeHours() {
        assertThrows(IllegalArgumentException.class,
                () -> new Course("CS102", " ", "Название", 3, 30, 0, 0, "ИТ"));
        Course course = demoCourse();
        assertThrows(IllegalArgumentException.class, () -> course.setLabHours(-1));
        assertEquals(15, course.getLabHours(), "после ошибки старое значение не должно измениться");
    }

    // ---------- Room ----------

    @Test
    void roomRejectsZeroCapacityAndMissingType() {
        assertThrows(IllegalArgumentException.class,
                () -> new Room("101", "A", 0, RoomType.LECTURE, ""));
        assertThrows(IllegalArgumentException.class,
                () -> new Room("101", "A", 30, null, ""));
    }

    @Test
    void roomFitsGroupUpToCapacity() {
        Room room = new Room("204", "B", 25, RoomType.COMPUTER, "25 ПК");
        assertTrue(room.fits(25));
        assertFalse(room.fits(26));
        assertEquals("B-204", room.toString());
    }

    // ---------- TimeSlot ----------

    @Test
    void timeSlotRejectsPairOutsideGrid() {
        assertThrows(IllegalArgumentException.class,
                () -> new TimeSlot(DayOfWeek.MONDAY, 0, LocalTime.of(8, 0), LocalTime.of(9, 30)));
        assertThrows(IllegalArgumentException.class,
                () -> new TimeSlot(DayOfWeek.MONDAY, 7, LocalTime.of(8, 0), LocalTime.of(9, 30)));
    }

    @Test
    void timeSlotRejectsEndBeforeStartAndWeekend() {
        assertThrows(IllegalArgumentException.class,
                () -> new TimeSlot(DayOfWeek.MONDAY, 1, LocalTime.of(9, 30), LocalTime.of(8, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> new TimeSlot(DayOfWeek.SATURDAY, 1, LocalTime.of(8, 0), LocalTime.of(9, 30)));
    }

    @Test
    void timeSlotSameSlotComparesDayAndPair() {
        TimeSlot a = new TimeSlot(DayOfWeek.TUESDAY, 2, LocalTime.of(9, 40), LocalTime.of(11, 10));
        TimeSlot b = new TimeSlot(DayOfWeek.TUESDAY, 2, LocalTime.of(9, 40), LocalTime.of(11, 10));
        TimeSlot c = new TimeSlot(DayOfWeek.TUESDAY, 3, LocalTime.of(11, 20), LocalTime.of(12, 50));
        assertTrue(a.sameSlot(b));
        assertFalse(a.sameSlot(c));
    }

    // ---------- Semester ----------

    @Test
    void semesterRejectsEndNotAfterStart() {
        LocalDate day = LocalDate.of(2026, 9, 1);
        assertThrows(IllegalArgumentException.class,
                () -> new Semester("2026-2027", 1, day, day, false));
        assertThrows(IllegalArgumentException.class,
                () -> new Semester("2026-2027", 1, day, day.minusDays(1), false));
    }

    @Test
    void semesterRejectsBadAcademicYearAndNumber() {
        LocalDate start = LocalDate.of(2026, 9, 1);
        LocalDate end = LocalDate.of(2026, 12, 25);
        assertThrows(IllegalArgumentException.class, () -> new Semester("2026", 1, start, end, false));
        assertThrows(IllegalArgumentException.class, () -> new Semester("2026-2028", 1, start, end, false));
        assertThrows(IllegalArgumentException.class, () -> new Semester("2026-2027", 3, start, end, false));
    }

    @Test
    void semesterContainsBoundaries() {
        Semester semester = demoSemester();
        assertTrue(semester.contains(LocalDate.of(2026, 9, 1)));
        assertTrue(semester.contains(LocalDate.of(2026, 12, 25)));
        assertFalse(semester.contains(LocalDate.of(2026, 12, 26)));
    }

    // ---------- StudentGroup ----------

    @Test
    void groupRejectsTooOldAdmissionYearAndBadCurator() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudentGroup("SE-9901", "Программная инженерия", 1999, null));
        assertThrows(IllegalArgumentException.class,
                () -> new StudentGroup("SE-2401", "Программная инженерия", 2024, 0L));
        assertEquals("SE-2401", demoGroup().getCode());
    }

    // ---------- CourseAssignment ----------

    @Test
    void assignmentNeedsAtLeastOnePairAndTeacher() {
        assertThrows(IllegalArgumentException.class,
                () -> new CourseAssignment(demoCourse(), demoGroup(), 1L, demoSemester(), 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new CourseAssignment(demoCourse(), demoGroup(), null, demoSemester(), 1, 1, 0));
        CourseAssignment ok = new CourseAssignment(demoCourse(), demoGroup(), 1L, demoSemester(), 1, 1, 1);
        assertEquals(3, ok.getTotalPairs());
    }

    // ---------- WeekParity ----------

    @Test
    void weekParityIntersections() {
        assertTrue(WeekParity.ALL.intersects(WeekParity.ODD));
        assertTrue(WeekParity.EVEN.intersects(WeekParity.ALL));
        assertTrue(WeekParity.ODD.intersects(WeekParity.ODD));
        assertFalse(WeekParity.ODD.intersects(WeekParity.EVEN));
    }
}
