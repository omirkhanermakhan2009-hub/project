package kz.ums.repository;

import kz.ums.exception.UmsException;
import kz.ums.model.Course;
import kz.ums.model.LabLesson;
import kz.ums.model.LectureLesson;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.PracticeLesson;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.model.Semester;
import kz.ums.model.StudentGroup;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * LessonRepository на настоящей схеме (01, 02, 03) в памяти.
 * RepositoryTestSupport лидера заранее кладёт курсы 1–2, группы 1–2 и семестр 1.
 */
class LessonRepositoryTest {

    private RepositoryTestSupport support;
    private LessonRepository lessons;
    private TimeSlotRepository slots;
    private Course course;
    private StudentGroup group1;
    private StudentGroup group2;
    private Semester semester;
    private Room hall;
    private Room computer;
    private long teacherA;
    private long teacherB;

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        lessons = new LessonRepository(support.db);
        slots = new TimeSlotRepository(support.db);
        course = new CourseRepository(support.db).findById(1L).orElseThrow();
        GroupRepository groups = new GroupRepository(support.db);
        group1 = groups.findById(1L).orElseThrow();
        group2 = groups.findById(2L).orElseThrow();
        semester = new SemesterRepository(support.db).findById(1L).orElseThrow();
        RoomRepository rooms = new RoomRepository(support.db);
        hall = rooms.save(new Room("101", "A", 120, RoomType.LECTURE, "проектор"));
        computer = rooms.save(new Room("204", "A", 25, RoomType.COMPUTER, "25 ПК"));
        teacherA = insertTeacher("000000000101");
        teacherB = insertTeacher("000000000102");
    }

    @AfterEach
    void tearDown() throws Exception {
        support.close();
    }

    /** Вымышленный преподаватель прямо в таблицу лидера: нужен только его id для внешнего ключа. */
    private long insertTeacher(String iin) throws Exception {
        try (Connection c = support.db.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("INSERT INTO teachers (last_name, first_name, iin) VALUES ('Тестов', 'Тест', '" + iin + "')");
            try (ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                return rs.getLong(1);
            }
        }
    }

    private TimeSlot slot(DayOfWeek day, int pair) {
        return slots.find(day, pair).orElseThrow();
    }

    private Lesson lesson(LessonType type, long teacher, StudentGroup group, Room room, TimeSlot slot, WeekParity parity) {
        return Lesson.create(type, course, teacher, group, room, slot, parity, semester);
    }

    @Test
    void timeSlotGridIsReadable() {
        TimeSlot mon1 = slot(DayOfWeek.MONDAY, 1);
        assertEquals(LocalTime.of(8, 0), mon1.getStart());
        assertEquals(30, slots.findAll().size());
    }

    @Test
    void savesAndReadsEveryLessonTypeAsItsSubclass() throws Exception {
        lessons.save(lesson(LessonType.LECTURE, teacherA, group1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        lessons.save(lesson(LessonType.PRACTICE, teacherA, group1, computer, slot(DayOfWeek.TUESDAY, 2), WeekParity.ALL));
        lessons.save(lesson(LessonType.LAB, teacherA, group1, computer, slot(DayOfWeek.WEDNESDAY, 3), WeekParity.ODD));

        List<Lesson> all = lessons.findAll(); // по дню и паре
        assertEquals(3, all.size());
        assertInstanceOf(LectureLesson.class, all.get(0));
        assertInstanceOf(PracticeLesson.class, all.get(1));
        assertInstanceOf(LabLesson.class, all.get(2));

        Lesson lab = all.get(2);
        assertEquals("C-1", lab.getCourse().getCode());
        assertEquals("A-204", lab.getRoom().toString());
        assertEquals(DayOfWeek.WEDNESDAY, lab.getTimeSlot().getDayOfWeek());
        assertEquals(WeekParity.ODD, lab.getWeekParity());
        assertEquals(group1.getId(), lab.getGroupId());
        assertEquals(semester.getAcademicYear(), lab.getSemester().getAcademicYear());
        assertEquals(semester.getId(), lab.getSemester().getId());
    }

    @Test
    void findsByGroupTeacherAndRoom() throws Exception {
        lessons.save(lesson(LessonType.LECTURE, teacherA, group1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        lessons.save(lesson(LessonType.PRACTICE, teacherB, group2, computer, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        lessons.save(lesson(LessonType.PRACTICE, teacherB, group1, computer, slot(DayOfWeek.FRIDAY, 6), WeekParity.ALL));

        assertEquals(2, lessons.findByGroup(group1.getId(), semester.getId()).size());
        assertEquals(1, lessons.findByGroup(group2.getId(), semester.getId()).size());
        assertEquals(2, lessons.findByTeacher(teacherB, semester.getId()).size());
        assertEquals(2, lessons.findByRoom(computer.getId(), semester.getId()).size());
        assertEquals(3, lessons.findBySemester(semester.getId()).size());
    }

    @Test
    void databaseRejectsSameRoomSameSlotSameParity() throws Exception {
        lessons.save(lesson(LessonType.LECTURE, teacherA, group1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ODD));
        UmsException e = assertThrows(UmsException.class, () -> lessons.save(
                lesson(LessonType.LECTURE, teacherB, group2, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ODD)));
        assertTrue(e.getMessage().startsWith("Аудитория"), e.getMessage());
    }

    @Test
    void databaseDoesNotSeeAllAgainstOdd() throws Exception {
        // ALL и ODD в одной аудитории и слоте — это конфликт, но UNIQUE его не ловит:
        // значения week_parity разные. Поэтому главная проверка — ConflictChecker (3Г).
        Lesson all = lessons.save(lesson(LessonType.LECTURE, teacherA, group1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        Lesson odd = lessons.save(lesson(LessonType.LECTURE, teacherB, group2, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ODD));
        assertTrue(all.overlaps(odd), "в коде пересечение видно");
        assertEquals(2, lessons.findAll().size(), "а база пропустила обе записи");
    }

    @Test
    void updateMovesLessonToAnotherSlotAndRoom() throws Exception {
        Lesson l = lessons.save(lesson(LessonType.PRACTICE, teacherA, group1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        l.setTimeSlot(slot(DayOfWeek.THURSDAY, 4));
        l.setRoom(computer);
        lessons.update(l);

        Lesson reloaded = lessons.findById(l.getId()).orElseThrow();
        assertEquals(DayOfWeek.THURSDAY, reloaded.getTimeSlot().getDayOfWeek());
        assertEquals(4, reloaded.getTimeSlot().getPairNumber());
        assertEquals(computer.getId(), reloaded.getRoom().getId());
    }

    @Test
    void roomAndCourseWithLessonsAreCountedAsInUse() throws Exception {
        assertEquals(0, new RoomRepository(support.db).countReferences(hall.getId()));
        lessons.save(lesson(LessonType.LECTURE, teacherA, group1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        assertEquals(1, new RoomRepository(support.db).countReferences(hall.getId()));
        assertEquals(1, new CourseRepository(support.db).countReferences(course.getId()));
        assertEquals(1, new GroupRepository(support.db).countReferences(group1.getId()));
    }

    @Test
    void lessonWithUnsavedRoomIsRejected() {
        Room notSaved = new Room("999", "Z", 10, RoomType.LECTURE, "");
        assertThrows(IllegalArgumentException.class, () -> lessons.save(
                lesson(LessonType.LECTURE, teacherA, group1, notSaved, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL)));
    }
}
