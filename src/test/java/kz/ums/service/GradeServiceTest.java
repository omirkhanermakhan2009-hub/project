package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.InvalidGradeException;
import kz.ums.interfaces.CourseProvider;
import kz.ums.interfaces.SemesterProvider;
import kz.ums.model.Course;
import kz.ums.model.Grade;
import kz.ums.model.Role;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.User;
import kz.ums.repository.GradeRepository;
import kz.ums.repository.GradeScaleRepository;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.repository.StudentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradeServiceTest {

    private RepositoryTestSupport support;
    private GradeService service;
    private Long studentId;
    private Long otherStudentId;

    private static void loginAs(Role role, Long personId) {
        SessionContext.getInstance().setCurrentUser(new User("u-" + role, "h", "s", role, personId, null));
    }

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        StudentRepository students = new StudentRepository(support.db);
        studentId = students.save(new Student("Иванов", "Иван", null, "050101500001", 1L)).getId();
        otherStudentId = students.save(new Student("Петров", "Пётр", null, "050101500002", 1L)).getId();

        // курс 1 — 3 кредита, курс 2 — 4 кредита
        CourseProvider courses = new CourseProvider() {
            public List<Course> findAll() { return List.of(); }
            public Optional<Course> findById(Long id) {
                return Optional.of(new Course("C-" + id, "Курс", "Курс", id == 1 ? 3 : 4, 1, 1, 0, "IT"));
            }
        };
        Semester first = new Semester("2026-2027", 1, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 31), true);
        first.setId(1L);
        Semester second = new Semester("2026-2027", 2, LocalDate.of(2027, 1, 15), LocalDate.of(2027, 5, 31), false);
        second.setId(2L);
        SemesterProvider semesters = new SemesterProvider() {
            public List<Semester> findAll() { return List.of(first, second); }
            public Optional<Semester> findById(Long id) { return Optional.of(id == 1 ? first : second); }
        };

        GradeCalculator calculator = GradeCalculator.fromConfig(new Properties(),
                new GradeScaleRepository(support.db).findAll());
        service = new GradeService(new GradeRepository(support.db), courses, semesters,
                calculator, new GpaCalculator(calculator));
        loginAs(Role.TEACHER, null);
    }

    @AfterEach
    void tearDown() throws Exception {
        SessionContext.getInstance().clear();
        support.close();
    }

    private Grade grade(Long student, long course, long semester, Integer rk1, Integer rk2, Integer exam) {
        return new Grade(student, course, semester, rk1, rk2, exam);
    }

    @Test
    void scoreOutsideZeroToHundredIsRejected() {
        assertThrows(InvalidGradeException.class, () -> service.setGrade(grade(studentId, 1, 1, 101, 70, 80)));
        InvalidGradeException negative = assertThrows(InvalidGradeException.class,
                () -> service.setGrade(grade(studentId, 1, 1, 70, -1, 80)));
        assertEquals(-1, negative.getValue());
        assertTrue(service.findByStudent(studentId).isEmpty());
    }

    @Test
    void gradebookWithOneInvalidGradeSavesNothing() {
        List<Grade> gradebook = List.of(
                grade(studentId, 1, 1, 80, 80, 80),
                grade(otherStudentId, 1, 1, 80, 80, 101));
        assertThrows(InvalidGradeException.class, () -> service.saveGradebook(gradebook));
        assertTrue(service.findByCourseAndSemester(1L, 1L).isEmpty());
    }

    @Test
    void gpaAndTranscriptMatchHandCalculation() throws Exception {
        service.saveGradebook(List.of(
                grade(studentId, 1, 1, 100, 100, 100),   // A 4.00, 3 кредита
                grade(studentId, 2, 1, 80, 70, 90),      // 81 → B 3.00, 4 кредита
                grade(studentId, 2, 2, 50, 50, 60)));    // 54 → D 1.00, 4 кредита

        // общий: (12 + 12 + 4) / 11 = 2.545… → 2.55
        assertEquals(new BigDecimal("2.55"), service.gpaOf(studentId));

        Map<Semester, BigDecimal> bySemester = service.gpaBySemester(studentId);
        assertEquals(List.of(new BigDecimal("3.43"), new BigDecimal("1.00")), List.copyOf(bySemester.values()));

        Map<Semester, List<Grade>> transcript = service.getTranscript(studentId);
        assertEquals(2, transcript.size());
        assertEquals(2, transcript.values().iterator().next().size());   // в 1-м семестре два курса
    }

    @Test
    void settingGradeAgainUpdatesInsteadOfDuplicating() throws Exception {
        service.setGrade(grade(studentId, 1, 1, 80, 70, null));
        service.setGrade(grade(studentId, 1, 1, 80, 70, 90));
        List<Grade> list = service.findByStudent(studentId);
        assertEquals(1, list.size());
        assertEquals(90, list.get(0).getExam());
    }

    @Test
    void studentSeesOnlyOwnGradesAndCannotEdit() throws Exception {
        service.setGrade(grade(studentId, 1, 1, 100, 100, 100));
        service.setGrade(grade(otherStudentId, 1, 1, 50, 50, 50));

        loginAs(Role.STUDENT, studentId);
        assertEquals(1, service.findByStudent(studentId).size());
        assertEquals(new BigDecimal("4.00"), service.gpaOf(studentId));
        assertThrows(AccessDeniedException.class, () -> service.findByStudent(otherStudentId));
        assertThrows(AccessDeniedException.class, () -> service.gpaOf(otherStudentId));
        assertThrows(AccessDeniedException.class, () -> service.findByCourseAndSemester(1L, 1L));
        assertThrows(AccessDeniedException.class,
                () -> service.setGrade(grade(studentId, 2, 1, 100, 100, 100)));
    }
}
