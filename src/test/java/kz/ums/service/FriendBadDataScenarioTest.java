package kz.ums.service;

import kz.ums.AppContext;
import kz.ums.database.DemoDataLoader;
import kz.ums.exception.DuplicateCodeException;
import kz.ums.exception.EntityInUseException;
import kz.ums.exception.ScheduleConflictException;
import kz.ums.model.Conflict;
import kz.ums.model.Course;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.model.Semester;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;
import kz.ums.report.Report;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.util.I18n;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Сценарий защиты второго участника «неверные данные» (docs/friend/bad-data-demo.md).
 * Каждый тест — один случай из документа и текст, который увидит пользователь.
 * Если сообщение в коде поменяется, тест упадёт и документ нужно будет обновить.
 */
class FriendBadDataScenarioTest {

    private RepositoryTestSupport support;
    private AppContext ctx;
    private Semester current;
    private StudentGroup group1;
    private StudentGroup group2;
    private Teacher teacher1;
    private Teacher teacher2;
    private Course course;

    @BeforeEach
    void setUp() throws Exception {
        I18n.setLanguage("ru");
        SessionContext.getInstance().clear();
        support = new RepositoryTestSupport();
        AppContext.init(support.db);
        ctx = AppContext.get();
        new DemoDataLoader(support.db, ctx.hasher).load();
        ctx.auth.login("admin", "admin12345");

        current = ctx.semesters.findCurrent().orElseThrow();
        group1 = ctx.groups.findById(1L).orElseThrow();     // в ней демо-студенты
        group2 = ctx.groups.findById(2L).orElseThrow();     // пустая
        List<Teacher> teachers = ctx.teachers.findAll();
        teacher1 = teachers.get(0);
        teacher2 = teachers.get(1);
        course = ctx.courses.findAll().get(0);
    }

    @AfterEach
    void tearDown() throws Exception {
        SessionContext.getInstance().clear();
        support.close();
    }

    private Lesson lecture(Teacher t, StudentGroup g, Room r, int pair, WeekParity parity) {
        TimeSlot slot = ctx.timeSlots.find(DayOfWeek.MONDAY, pair).orElseThrow();
        return Lesson.create(LessonType.LECTURE, course, t.getId(), g, r, slot, parity, current);
    }

    private Room room(String number, int capacity) throws Exception {
        return ctx.rooms.create(new Room(number, "B", capacity, RoomType.LECTURE, ""));
    }

    private static List<Conflict.Type> types(ScheduleConflictException e) {
        return e.getConflicts().stream().map(Conflict::getType).toList();
    }

    @Test
    void case1_courseCodeTaken() {
        String code = course.getCode();
        DuplicateCodeException e = assertThrows(DuplicateCodeException.class, () ->
                ctx.courses.create(new Course(code, "Жаңа", "Новый", 3, 15, 15, 0, "ИТ")));
        assertEquals("Курс с кодом " + code + " уже есть", e.getMessage());
    }

    @Test
    void case2_deleteGroupWithStudents() {
        EntityInUseException e = assertThrows(EntityInUseException.class, () -> ctx.groups.delete(group1.getId()));
        assertTrue(e.getMessage().startsWith("Группу нельзя удалить: на неё ссылаются ещё "), e.getMessage());
        assertTrue(ctx.groups.findById(group1.getId()).isPresent(), "группа осталась на месте");
    }

    @Test
    void case3_roomBusy() throws Exception {
        Room room = room("305", 40);
        ctx.schedule.place(lecture(teacher1, group1, room, 1, WeekParity.ALL));
        ScheduleConflictException e = assertThrows(ScheduleConflictException.class, () ->
                ctx.schedule.place(lecture(teacher2, group2, room, 1, WeekParity.ALL)));
        assertEquals(List.of(Conflict.Type.ROOM_BUSY), types(e));
        assertTrue(e.getMessage().startsWith("Занятие не поставлено, конфликтов: 1\n— Аудитория B-305 занята (каждую неделю): "),
                e.getMessage());
    }

    @Test
    void case4_teacherBusy() throws Exception {
        ctx.schedule.place(lecture(teacher1, group1, room("305", 40), 1, WeekParity.ALL));
        ScheduleConflictException e = assertThrows(ScheduleConflictException.class, () ->
                ctx.schedule.place(lecture(teacher1, group2, room("306", 40), 1, WeekParity.ALL)));
        assertEquals(List.of(Conflict.Type.TEACHER_BUSY), types(e));
        assertTrue(e.getMessage().contains("— Преподаватель уже ведёт занятие (каждую неделю): "), e.getMessage());
    }

    @Test
    void case5_roomSmallerThanGroup() throws Exception {
        int size = new ConflictChecker(ctx.students).groupSize(group1.getId());
        assertTrue(size > 2, "в демо-группе больше двух студентов");
        ScheduleConflictException e = assertThrows(ScheduleConflictException.class, () ->
                ctx.schedule.place(lecture(teacher1, group1, room("101", 2), 1, WeekParity.ALL)));
        assertEquals(List.of(Conflict.Type.ROOM_CAPACITY), types(e));
        assertTrue(e.getMessage().contains("— В группе " + group1.getCode() + " " + size
                + " студентов, а в аудитории B-101 2 мест"), e.getMessage());
    }

    @Test
    void case6_oddAgainstAllConflictsButOddAgainstEvenDoesNot() throws Exception {
        Room room = room("305", 40);
        ctx.schedule.place(lecture(teacher1, group1, room, 1, WeekParity.ALL));
        ScheduleConflictException e = assertThrows(ScheduleConflictException.class, () ->
                ctx.schedule.place(lecture(teacher2, group2, room, 1, WeekParity.ODD)));
        assertEquals(List.of(Conflict.Type.ROOM_BUSY), types(e));

        // а нечётная и чётная неделя друг другу не мешают
        Room other = room("306", 40);
        ctx.schedule.place(lecture(teacher1, group1, other, 2, WeekParity.ODD));
        ctx.schedule.place(lecture(teacher2, group2, other, 2, WeekParity.EVEN));
        assertEquals(3, ctx.schedule.search(current.getId(), null, null, null).size());
    }

    @Test
    void sameCasesInKazakh() throws Exception {
        I18n.setLanguage("kk");
        try {
            String code = course.getCode();
            DuplicateCodeException dup = assertThrows(DuplicateCodeException.class, () ->
                    ctx.courses.create(new Course(code, "Жаңа", "Новый", 3, 15, 15, 0, "ИТ")));
            assertEquals(code + " коды бар курс бұрыннан бар", dup.getMessage());

            EntityInUseException inUse = assertThrows(EntityInUseException.class, () -> ctx.groups.delete(group1.getId()));
            assertTrue(inUse.getMessage().startsWith("Топты жою мүмкін емес: оған тағы "), inUse.getMessage());

            Room room = room("305", 40);
            ctx.schedule.place(lecture(teacher1, group1, room, 1, WeekParity.ALL));
            ScheduleConflictException busy = assertThrows(ScheduleConflictException.class, () ->
                    ctx.schedule.place(lecture(teacher2, group2, room, 1, WeekParity.ODD)));
            assertTrue(busy.getMessage().startsWith("Сабақ қойылмады, қақтығыстар саны: 1\n— B-305 аудиториясы бос емес (әр апта): ДӘР "),
                    busy.getMessage());
            assertTrue(busy.getMessage().contains("Дүйсенбі, 1-жұп"), "день и пара тоже на казахском");
        } finally {
            I18n.setLanguage("ru");
        }
    }

    @Test
    void case7_reportWithoutData(@TempDir Path dir) throws Exception {
        Report report = ctx.reports.gpaRating(group2.getId());   // в группе нет студентов
        assertTrue(report.getResult().rows().isEmpty());
        assertFalse(report.getResult().headers().isEmpty(), "заголовки есть даже у пустого отчёта");

        Path csv = dir.resolve("empty.csv");
        report.exportCsv(csv);
        List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
        assertTrue(lines.size() >= 2, "в файле есть название и строка заголовков");
    }
}
