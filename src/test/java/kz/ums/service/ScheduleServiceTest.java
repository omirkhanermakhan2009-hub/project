package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.RoomCapacityException;
import kz.ums.exception.ScheduleConflictException;
import kz.ums.interfaces.StudentProvider;
import kz.ums.model.Conflict;
import kz.ums.model.Course;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.Role;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;
import kz.ums.repository.CourseRepository;
import kz.ums.repository.GroupRepository;
import kz.ums.repository.LessonRepository;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.repository.RoomRepository;
import kz.ums.repository.SemesterRepository;
import kz.ums.repository.TimeSlotRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static kz.ums.service.ReferenceTestSupport.insert;
import static kz.ums.service.ReferenceTestSupport.loginAs;
import static kz.ums.service.ReferenceTestSupport.logout;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ScheduleService на настоящей схеме в памяти: сохранение, конфликты, перенос и права. */
class ScheduleServiceTest {

    private static final long STUDENT_ID = 500L;

    /** Заглушка StudentService: в группе 1 — 20 студентов, в группе 2 — 30; студент 500 учится в группе 1. */
    private static final StudentProvider STUDENTS = new StudentProvider() {
        @Override
        public List<Student> findAll() {
            return List.of();
        }

        @Override
        public Optional<Student> findById(Long id) {
            if (id != STUDENT_ID) {
                return Optional.empty();
            }
            Student me = new Student();
            me.setId(STUDENT_ID);
            me.setGroupId(1L);
            return Optional.of(me);
        }

        @Override
        public List<Student> findByGroup(Long groupId) {
            List<Student> list = new ArrayList<>();
            for (int i = 0; i < (groupId == 1L ? 20 : 30); i++) {
                list.add(new Student());
            }
            return list;
        }

        @Override
        public void assignToGroup(Long studentId, Long groupId) {
        }
    };

    private RepositoryTestSupport support;
    private ScheduleService schedule;
    private TimeSlotRepository slots;
    private Course course;
    private StudentGroup g1;
    private StudentGroup g2;
    private Semester semester;
    private Room hall;
    private Room computer;
    private long teacherA;
    private long teacherB;

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        schedule = new ScheduleService(new LessonRepository(support.db), new ConflictChecker(STUDENTS), STUDENTS);
        slots = new TimeSlotRepository(support.db);
        course = new CourseRepository(support.db).findById(1L).orElseThrow();
        g1 = new GroupRepository(support.db).findById(1L).orElseThrow();
        g2 = new GroupRepository(support.db).findById(2L).orElseThrow();
        semester = new SemesterRepository(support.db).findById(1L).orElseThrow();
        RoomRepository rooms = new RoomRepository(support.db);
        hall = rooms.save(new Room("101", "A", 100, RoomType.LECTURE, ""));
        computer = rooms.save(new Room("204", "B", 25, RoomType.COMPUTER, ""));
        teacherA = insert(support.db, "INSERT INTO teachers (last_name, first_name, iin) VALUES ('А', 'А', '000000000201')");
        teacherB = insert(support.db, "INSERT INTO teachers (last_name, first_name, iin) VALUES ('Б', 'Б', '000000000202')");
        loginAs(Role.ADMIN);
    }

    @AfterEach
    void tearDown() throws Exception {
        logout();
        support.close();
    }

    private TimeSlot slot(DayOfWeek day, int pair) {
        return slots.find(day, pair).orElseThrow();
    }

    private Lesson lesson(LessonType type, long teacher, StudentGroup group, Room room, TimeSlot slot, WeekParity p) {
        return Lesson.create(type, course, teacher, group, room, slot, p, semester);
    }

    @Test
    void placedLessonsShowUpByDayInOrder() throws Exception {
        schedule.place(lesson(LessonType.PRACTICE, teacherA, g1, hall, slot(DayOfWeek.TUESDAY, 3), WeekParity.ALL));
        schedule.place(lesson(LessonType.LECTURE, teacherA, g1, hall, slot(DayOfWeek.MONDAY, 2), WeekParity.ALL));
        schedule.place(lesson(LessonType.LECTURE, teacherB, g1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));

        Map<DayOfWeek, List<Lesson>> week = schedule.lessonsForGroup(g1.getId(), semester.getId());
        assertEquals(List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY), new ArrayList<>(week.keySet()));
        assertEquals(1, week.get(DayOfWeek.MONDAY).get(0).getTimeSlot().getPairNumber());
        assertEquals(2, week.get(DayOfWeek.MONDAY).get(1).getTimeSlot().getPairNumber());
    }

    @Test
    void busyRoomGivesClearRefusalAndSavesNothing() throws Exception {
        schedule.place(lesson(LessonType.LECTURE, teacherA, g1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ODD));

        ScheduleConflictException e = assertThrows(ScheduleConflictException.class, () -> schedule.place(
                lesson(LessonType.LECTURE, teacherB, g2, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL)));

        assertEquals(1, e.getConflicts().size());
        assertEquals(Conflict.Type.ROOM_BUSY, e.getConflicts().get(0).getType());
        assertTrue(e.getMessage().contains("A-101"), e.getMessage());
        assertEquals(1, schedule.search(semester.getId(), null, null, null).size());
    }

    @Test
    void groupTooBigGivesRoomCapacityException() {
        RoomCapacityException e = assertThrows(RoomCapacityException.class, () -> schedule.place(
                lesson(LessonType.PRACTICE, teacherA, g2, computer, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL)));
        assertEquals(30, e.getGroupSize());
        assertEquals(25, e.getCapacity());
        assertInstanceOf(ScheduleConflictException.class, e, "экран, ловящий общее исключение, поймает и это");
    }

    @Test
    void moveToFreeSlotAndOntoOwnPlace() throws Exception {
        Lesson l = schedule.place(lesson(LessonType.LECTURE, teacherA, g1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        schedule.place(lesson(LessonType.LECTURE, teacherB, g2, hall, slot(DayOfWeek.MONDAY, 2), WeekParity.ALL));

        // на своё же место — не конфликт
        schedule.move(l.getId(), slot(DayOfWeek.MONDAY, 1), hall);
        // на занятое — конфликт
        assertThrows(ScheduleConflictException.class, () -> schedule.move(l.getId(), slot(DayOfWeek.MONDAY, 2), hall));
        // на свободное — переносится
        schedule.move(l.getId(), slot(DayOfWeek.FRIDAY, 6), computer);

        List<Lesson> mine = schedule.search(semester.getId(), null, teacherA, null);
        assertEquals(DayOfWeek.FRIDAY, mine.get(0).getTimeSlot().getDayOfWeek());
        assertEquals(computer.getId(), mine.get(0).getRoom().getId());
    }

    @Test
    void studentSeesOnlyOwnGroup() throws Exception {
        schedule.place(lesson(LessonType.LECTURE, teacherA, g1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        schedule.place(lesson(LessonType.LECTURE, teacherB, g2, hall, slot(DayOfWeek.MONDAY, 2), WeekParity.ALL));

        loginAs(Role.STUDENT, STUDENT_ID);
        assertEquals(1, schedule.mySchedule(semester.getId()).get(DayOfWeek.MONDAY).size());
        assertEquals(1, schedule.lessonsForGroup(g1.getId(), semester.getId()).size());
        assertThrows(AccessDeniedException.class, () -> schedule.lessonsForGroup(g2.getId(), semester.getId()));
        assertThrows(AccessDeniedException.class, () -> schedule.lessonsForTeacher(teacherA, semester.getId()));
    }

    @Test
    void teacherSeesOnlyOwnLessonsAndCannotEdit() throws Exception {
        schedule.place(lesson(LessonType.LECTURE, teacherA, g1, hall, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        schedule.place(lesson(LessonType.LECTURE, teacherB, g2, hall, slot(DayOfWeek.MONDAY, 2), WeekParity.ALL));

        loginAs(Role.TEACHER, teacherA);
        Map<DayOfWeek, List<Lesson>> mine = schedule.mySchedule(semester.getId());
        assertEquals(1, mine.get(DayOfWeek.MONDAY).size());
        assertEquals(teacherA, mine.get(DayOfWeek.MONDAY).get(0).getTeacherId());
        assertThrows(AccessDeniedException.class, () -> schedule.lessonsForTeacher(teacherB, semester.getId()));
        assertThrows(AccessDeniedException.class, () -> schedule.place(
                lesson(LessonType.LECTURE, teacherA, g1, hall, slot(DayOfWeek.FRIDAY, 1), WeekParity.ALL)));
    }

    @Test
    void searchByRoomAndSortByRoom() throws Exception {
        schedule.place(lesson(LessonType.PRACTICE, teacherA, g1, computer, slot(DayOfWeek.MONDAY, 1), WeekParity.ALL));
        schedule.place(lesson(LessonType.LECTURE, teacherB, g2, hall, slot(DayOfWeek.TUESDAY, 1), WeekParity.ALL));

        assertEquals(1, schedule.search(semester.getId(), null, null, computer.getId()).size());

        List<Lesson> byRoom = ScheduleService.sort(schedule.search(semester.getId(), null, null, null),
                ScheduleService.SortField.ROOM);
        assertEquals(List.of("A-101", "B-204"), byRoom.stream().map(l -> l.getRoom().toString()).toList());
    }
}
