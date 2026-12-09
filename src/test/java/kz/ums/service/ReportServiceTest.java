package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.UmsException;
import kz.ums.interfaces.GradeProvider;
import kz.ums.interfaces.StudentProvider;
import kz.ums.interfaces.TeacherProvider;
import kz.ums.model.Course;
import kz.ums.model.CourseAssignment;
import kz.ums.model.Grade;
import kz.ums.model.Role;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.report.Report;
import kz.ums.report.ReportResult;
import kz.ums.repository.CourseAssignmentRepository;
import kz.ums.repository.CourseRepository;
import kz.ums.repository.GroupRepository;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.repository.SemesterRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static kz.ums.service.ReferenceTestSupport.loginAs;
import static kz.ums.service.ReferenceTestSupport.logout;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ReportService: нагрузка из базы (course_assignments) и права ролей. Оценки и люди — заглушки. */
class ReportServiceTest {

    private static final long TEACHER_A = 7L;
    private static final long TEACHER_B = 8L;

    /** Группа 1 — студенты 1 и 2, группа 2 — студент 3. */
    private static final StudentProvider STUDENTS = new StudentProvider() {
        private final List<Student> all = List.of(student(1, "Алиев", 1), student(2, "Бекова", 1),
                student(3, "Ким", 2));

        @Override
        public List<Student> findAll() {
            return all;
        }

        @Override
        public Optional<Student> findById(Long id) {
            return all.stream().filter(s -> s.getId().equals(id)).findFirst();
        }

        @Override
        public List<Student> findByGroup(Long groupId) {
            return all.stream().filter(s -> s.getGroupId().equals(groupId)).toList();
        }

        @Override
        public void assignToGroup(Long studentId, Long groupId) {
        }
    };

    private static final GradeProvider GRADES = new GradeProvider() {
        @Override
        public List<Grade> findByStudent(Long studentId) {
            return List.of(new Grade(studentId, 1L, 1L, 30, 30, 60));
        }

        @Override
        public List<Grade> findByCourseAndSemester(Long courseId, Long semesterId) {
            return List.of(new Grade(1L, courseId, semesterId, 30, 30, 60));
        }

        @Override
        public BigDecimal gpaOf(Long studentId) {
            return new BigDecimal("2.50");
        }
    };

    private static final TeacherProvider TEACHERS = new TeacherProvider() {
        @Override
        public List<Teacher> findAll() {
            return List.of();
        }

        @Override
        public Optional<Teacher> findById(Long id) {
            Teacher t = new Teacher("Преподаватель", String.valueOf(id), null, "ИТ");
            t.setId(id);
            t.setWeeklyHours(10);
            return Optional.of(t);
        }
    };

    private static Student student(long id, String lastName, long groupId) {
        Student s = new Student(lastName, "Тест", null, String.format("%012d", id), groupId);
        s.setId(id);
        return s;
    }

    private RepositoryTestSupport support;
    private CourseAssignmentRepository assignments;
    private ReportService reports;
    private Course c1;
    private Course c2;
    private StudentGroup g1;
    private StudentGroup g2;
    private Semester s1;

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        assignments = new CourseAssignmentRepository(support.db);
        CourseRepository courseRepo = new CourseRepository(support.db);
        GroupRepository groupRepo = new GroupRepository(support.db);
        SemesterRepository semesterRepo = new SemesterRepository(support.db);
        reports = new ReportService(GRADES,
                g -> new GradeResult(BigDecimal.valueOf(g.getExam()), "C", new BigDecimal("2.0"), true, true),
                STUDENTS, TEACHERS, new CourseService(courseRepo), new GroupService(groupRepo, TEACHERS),
                new SemesterService(semesterRepo), assignments);

        c1 = courseRepo.findById(1L).orElseThrow();
        c2 = courseRepo.findById(2L).orElseThrow();
        g1 = groupRepo.findById(1L).orElseThrow();
        g2 = groupRepo.findById(2L).orElseThrow();
        s1 = semesterRepo.findById(1L).orElseThrow();

        // преподаватель A: курс 1 у группы 1 (2 пары) и курс 2 у группы 1 (1 пара); B: курс 2 у группы 2
        assignments.save(new CourseAssignment(c1, g1, TEACHER_A, s1, 1, 1, 0));
        assignments.save(new CourseAssignment(c2, g1, TEACHER_A, s1, 0, 0, 1));
        assignments.save(new CourseAssignment(c2, g2, TEACHER_B, s1, 1, 0, 0));
        loginAs(Role.ADMIN);
    }

    @AfterEach
    void tearDown() throws Exception {
        logout();
        support.close();
    }

    @Test
    void assignmentRepositoryReadsWithJoinAndRejectsDuplicate() {
        List<CourseAssignment> mine = assignments.findByTeacher(TEACHER_A, s1.getId());
        assertEquals(2, mine.size());
        assertEquals("C-1", mine.get(0).getCourse().getCode());
        assertEquals("G-1", mine.get(0).getGroup().getCode());
        assertEquals(s1.getAcademicYear(), mine.get(0).getSemester().getAcademicYear());
        assertTrue(assignments.findByTeacher(TEACHER_A, 2L).isEmpty());

        assertThrows(UmsException.class, () -> assignments.save(new CourseAssignment(c1, g1, TEACHER_B, s1, 1, 0, 0)));
    }

    @Test
    void adminGetsTeacherLoadFromDatabase() {
        var load = reports.teacherLoad(TEACHER_A, s1.getId());
        assertEquals(2, load.getResult().rows().size());
        assertEquals(6, load.getTotalHours());                         // 3 пары × 2 часа
        assertEquals(new BigDecimal("60.00"), load.getRatePercent());  // 6 из 10
    }

    @Test
    void teacherSeesOnlyOwnLoadCoursesAndGroups() {
        loginAs(Role.TEACHER, TEACHER_A);

        reports.teacherLoad(TEACHER_A, s1.getId());
        assertThrows(AccessDeniedException.class, () -> reports.teacherLoad(TEACHER_B, s1.getId()));

        reports.courseStats(c1.getId(), s1.getId());
        reports.groupGradeSheet(g1.getId(), c2.getId(), s1.getId());
        assertThrows(AccessDeniedException.class, () -> reports.groupGradeSheet(g2.getId(), c2.getId(), s1.getId()));

        // «все группы» для преподавателя — только его группа 1: студенты 1 и 2
        assertEquals(2, reports.gpaRating(null).getResult().rows().size());
        assertThrows(AccessDeniedException.class, () -> reports.gpaRating(g2.getId()));
        assertThrows(AccessDeniedException.class, () -> reports.riskGroup(g2.getId(), null));
    }

    @Test
    void teacherWithoutCourseCannotSeeItsStats() {
        loginAs(Role.TEACHER, TEACHER_B);
        assertThrows(AccessDeniedException.class, () -> reports.courseStats(c1.getId(), s1.getId()));
    }

    @Test
    void studentHasNoReports() {
        loginAs(Role.STUDENT, 1L);
        assertThrows(AccessDeniedException.class, () -> reports.gpaRating(null));
        assertThrows(AccessDeniedException.class, () -> reports.courseStats(c1.getId(), s1.getId()));
    }

    @Test
    void adminPackRunsAllFiveReports() {
        List<Report> pack = reports.semesterPack(g1.getId(), c1.getId(), s1.getId(), TEACHER_A);
        assertEquals(5, pack.size());
        for (Report r : pack) {
            assertTrue(r.getGeneratedAt() != null, r.getTitle());
        }
    }

    @Test
    void teacherCannotTakeWholeSemesterPack() {
        loginAs(Role.TEACHER, TEACHER_A);   // право VIEW_REPORTS у него есть, но пакет — только админу
        assertThrows(AccessDeniedException.class,
                () -> reports.semesterPack(g1.getId(), c1.getId(), s1.getId(), TEACHER_A));
    }

    @Test
    void sortComparesNumbersAsNumbersAndKeepsDashesLast() {
        ReportResult r = new ReportResult("t", LocalDateTime.now(), List.of("Имя", "Балл"),
                List.of(List.of("Ким", "85.50"), List.of("Алиев", "—"), List.of("Бекова", "9")), List.of());

        assertEquals(List.of("9", "85.50", "—"), column(ReportService.sort(r, 1, true), 1));
        assertEquals(List.of("85.50", "9", "—"), column(ReportService.sort(r, 1, false), 1));
        assertEquals(List.of("Алиев", "Бекова", "Ким"), column(ReportService.sort(r, 0, true), 0));
        assertThrows(IllegalArgumentException.class, () -> ReportService.sort(r, 5, true));
    }

    private static List<String> column(ReportResult r, int i) {
        return r.rows().stream().map(row -> row.get(i)).toList();
    }
}
