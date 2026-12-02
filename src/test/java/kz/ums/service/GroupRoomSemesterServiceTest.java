package kz.ums.service;

import kz.ums.exception.DuplicateCodeException;
import kz.ums.exception.EntityInUseException;
import kz.ums.interfaces.TeacherProvider;
import kz.ums.model.Role;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.model.Semester;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.repository.GroupRepository;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.repository.RoomRepository;
import kz.ums.repository.SemesterRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static kz.ums.service.ReferenceTestSupport.loginAs;
import static kz.ums.service.ReferenceTestSupport.logout;
import static kz.ums.service.ReferenceTestSupport.sql;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** В базе заранее есть группы G-1 и G-2 (2024) и текущий семестр 2026-2027/1 (id 1). */
class GroupRoomSemesterServiceTest {

    /** Заглушка вместо TeacherService лидера: существует только преподаватель с id 7. */
    private static final TeacherProvider TEACHERS = new TeacherProvider() {
        @Override
        public List<Teacher> findAll() {
            return List.of();
        }

        @Override
        public Optional<Teacher> findById(Long id) {
            return id == 7L ? Optional.of(new Teacher()) : Optional.empty();
        }
    };

    private RepositoryTestSupport support;
    private GroupService groups;
    private RoomService rooms;
    private SemesterService semesters;

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        groups = new GroupService(new GroupRepository(support.db), TEACHERS);
        rooms = new RoomService(new RoomRepository(support.db));
        semesters = new SemesterService(new SemesterRepository(support.db));
        loginAs(Role.ADMIN);
    }

    @AfterEach
    void tearDown() throws Exception {
        logout();
        support.close();
    }

    // ---------- группы ----------

    @Test
    void groupWithoutCuratorIsSavedWithNull() throws Exception {
        StudentGroup g = groups.create(new StudentGroup("se-2401", "Программная инженерия", 2024, null));
        StudentGroup reloaded = groups.findById(g.getId()).orElseThrow();
        assertEquals("SE-2401", reloaded.getCode());
        assertNull(reloaded.getCuratorId(), "NULL из базы не должен превращаться в 0");
    }

    @Test
    void duplicateGroupCodeIsRejected() throws Exception {
        assertThrows(DuplicateCodeException.class,
                () -> groups.create(new StudentGroup("g-1", "Другая", 2025, null)));
    }

    @Test
    void curatorMustExist() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> groups.create(new StudentGroup("SE-2402", "ПИ", 2024, 99L)));
        StudentGroup ok = groups.create(new StudentGroup("SE-2403", "ПИ", 2024, 7L));
        assertEquals(7L, groups.findById(ok.getId()).orElseThrow().getCuratorId());
    }

    @Test
    void groupWithStudentCannotBeDeleted() throws Exception {
        sql(support.db, "INSERT INTO students (last_name, first_name, iin, group_id) "
                + "VALUES ('Тестов', 'Тест', '000000000001', 1)");
        assertThrows(EntityInUseException.class, () -> groups.delete(1L));
        groups.delete(2L); // в G-2 никого нет
        assertTrue(groups.findById(2L).isEmpty());
    }

    @Test
    void searchAndSortGroups() throws Exception {
        groups.create(new StudentGroup("IS-2301", "Информационные системы", 2023, null));
        groups.create(new StudentGroup("IS-2501", "Информационные системы", 2025, null));

        assertEquals(2, groups.search("информац").size());

        List<StudentGroup> byYear = GroupService.sort(groups.findAll(), GroupService.SortField.ADMISSION_YEAR, true);
        // 2023, затем две группы 2024 по коду, затем 2025
        assertEquals(List.of("IS-2301", "G-1", "G-2", "IS-2501"),
                byYear.stream().map(StudentGroup::getCode).toList());
    }

    // ---------- аудитории ----------

    @Test
    void filterRoomsByTypeAndCapacity() throws Exception {
        rooms.create(new Room("101", "A", 120, RoomType.LECTURE, "проектор"));
        rooms.create(new Room("204", "A", 25, RoomType.COMPUTER, "25 ПК"));
        rooms.create(new Room("305", "B", 30, RoomType.COMPUTER, "30 ПК"));
        rooms.create(new Room("12", "B", 15, RoomType.LAB, ""));

        List<Room> computer = rooms.filter(RoomType.COMPUTER, 20);
        assertEquals(List.of("A-204", "B-305"), computer.stream().map(Room::toString).toList());

        assertEquals(1, rooms.filter(RoomType.COMPUTER, 26).size());
        assertEquals(3, rooms.filter(null, 25).size()); // любой тип
    }

    @Test
    void sameRoomNumberOnlyOncePerBuilding() throws Exception {
        rooms.create(new Room("101", "A", 30, RoomType.LECTURE, ""));
        rooms.create(new Room("101", "B", 30, RoomType.LECTURE, ""));
        assertThrows(DuplicateCodeException.class,
                () -> rooms.create(new Room("101", "A", 50, RoomType.LAB, "")));
        assertEquals(RoomType.LECTURE, rooms.findAll().get(0).getType());
    }

    // ---------- семестры ----------

    @Test
    void onlyOneSemesterIsCurrent() throws Exception {
        assertEquals(1L, semesters.findCurrent().orElseThrow().getId());

        Semester spring = semesters.create(new Semester("2026-2027", 2,
                LocalDate.of(2027, 1, 20), LocalDate.of(2027, 5, 30), true));

        assertEquals(spring.getId(), semesters.findCurrent().orElseThrow().getId());
        assertEquals(1, semesters.findAll().stream().filter(Semester::isCurrent).count());

        semesters.makeCurrent(1L);
        assertEquals(1L, semesters.findCurrent().orElseThrow().getId());
    }

    @Test
    void semesterDatesSurviveDatabaseRoundTrip() throws Exception {
        Semester s = semesters.create(new Semester("2027-2028", 1,
                LocalDate.of(2027, 9, 1), LocalDate.of(2027, 12, 28), false));
        Semester reloaded = semesters.findById(s.getId()).orElseThrow();
        assertEquals(LocalDate.of(2027, 9, 1), reloaded.getStartDate());
        assertEquals(LocalDate.of(2027, 12, 28), reloaded.getEndDate());
    }
}
