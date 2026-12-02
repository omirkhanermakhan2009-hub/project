package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.DuplicateIinException;
import kz.ums.exception.ValidationException;
import kz.ums.interfaces.GradeProvider;
import kz.ums.model.Grade;
import kz.ums.model.Role;
import kz.ums.model.Student;
import kz.ums.model.StudentStatus;
import kz.ums.model.Teacher;
import kz.ums.model.User;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.repository.StudentRepository;
import kz.ums.repository.TeacherRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentServiceTest {

    /** GPA для сортировки берём из заглушки: формулу считает модуль оценок, не этот сервис. */
    private final Map<Long, BigDecimal> gpa = new java.util.HashMap<>();
    private final GradeProvider gradeStub = new GradeProvider() {
        public List<Grade> findByStudent(Long id) { return List.of(); }
        public List<Grade> findByCourseAndSemester(Long c, Long s) { return List.of(); }
        public BigDecimal gpaOf(Long id) { return gpa.getOrDefault(id, BigDecimal.ZERO); }
    };

    private RepositoryTestSupport support;
    private StudentService service;
    private TeacherService teacherService;

    private static void loginAs(Role role, Long personId) {
        SessionContext.getInstance().setCurrentUser(new User("u-" + role, "h", "s", role, personId, null));
    }

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        service = new StudentService(new StudentRepository(support.db), gradeStub);
        teacherService = new TeacherService(new TeacherRepository(support.db));
        loginAs(Role.ADMIN, null);
    }

    @AfterEach
    void tearDown() throws Exception {
        SessionContext.getInstance().clear();
        support.close();
    }

    private Student student(String last, String iin) {
        return new Student(last, "Иван", "Иванович", iin, 1L);
    }

    @Test
    void rejectsStudentYoungerThanFifteen() {
        Student s = student("Юный", "100101500001");
        s.setBirthDate(LocalDate.now().minusYears(14));
        assertThrows(ValidationException.class, () -> service.create(s));
    }

    @Test
    void duplicateIinIsRejected() throws Exception {
        service.create(student("Иванов", "050101500123"));
        assertThrows(DuplicateIinException.class, () -> service.create(student("Петров", "050101500123")));
    }

    @Test
    void expulsionNeedsReason() throws Exception {
        Student s = service.create(student("Иванов", "050101500123"));
        assertThrows(ValidationException.class, () -> service.changeStatus(s.getId(), StudentStatus.EXPELLED, "  "));

        service.changeStatus(s.getId(), StudentStatus.EXPELLED, "неуспеваемость");
        Student read = service.findById(s.getId()).orElseThrow();
        assertEquals(StudentStatus.EXPELLED, read.getStatus());
        assertEquals("неуспеваемость", read.getStatusReason());
    }

    @Test
    void searchFindsByPartOfNameAndBlankReturnsAll() throws Exception {
        service.create(student("Сатыбалдиев", "050101500001"));
        service.create(student("Иманов", "050101500002"));
        assertEquals(1, service.search("тыбал").size());
        assertEquals(2, service.search("").size());
    }

    @Test
    void sortsByTwoFieldsAscendingAndDescending() throws Exception {
        Student a = service.create(student("Алиев", "050101500003"));
        Student b = service.create(student("Байжанов", "050101500001"));
        Student c = service.create(student("Волков", "050101500002"));
        gpa.put(a.getId(), new BigDecimal("2.50"));
        gpa.put(b.getId(), new BigDecimal("3.90"));
        gpa.put(c.getId(), new BigDecimal("3.10"));
        List<Student> all = service.findAll();

        assertEquals("Алиев", service.sortBy(all, SortField.LAST_NAME, true).get(0).getLastName());
        assertEquals("Волков", service.sortBy(all, SortField.LAST_NAME, false).get(0).getLastName());
        assertEquals("Байжанов", service.sortBy(all, SortField.IIN, true).get(0).getLastName());
        assertEquals("Байжанов", service.sortBy(all, SortField.GPA, false).get(0).getLastName());   // лучший GPA первым
        assertEquals("Алиев", service.sortBy(all, SortField.GPA, true).get(0).getLastName());
    }

    @Test
    void csvImportCollectsRowErrorsAndKeepsGoing(@TempDir Path dir) throws Exception {
        Path csv = dir.resolve("students.csv");
        Files.writeString(csv, String.join("\n",
                "фамилия;имя;отчество;иин;дата;email;телефон;группа",
                "Алиев;Али;;050101500001;2005-03-01;ali@example.kz;;1",
                "Битый;Ряд;;12345;;;;",                       // ИИН не из 12 цифр
                "Волков;Влад;;050101500002;;;;",
                "Дубль;Дмитрий;;050101500001;;;;",            // тот же ИИН уже встретился выше
                "Мало;Колонок"), java.nio.charset.StandardCharsets.UTF_8);

        ImportResult result = service.importFromCsv(csv);

        assertEquals(2, result.imported());
        assertEquals(3, result.errors().size());
        assertTrue(result.errors().get(0).startsWith("Строка 3:"));
        assertTrue(result.errors().get(1).startsWith("Строка 5:"));
        assertTrue(result.errors().get(2).startsWith("Строка 6:"));
        assertEquals(2, service.findAll().size());
    }

    @Test
    void assignToGroupMovesStudent() throws Exception {
        Student s = service.create(student("Иванов", "050101500123"));
        service.assignToGroup(s.getId(), 2L);
        assertEquals(2L, service.findById(s.getId()).orElseThrow().getGroupId());
        assertEquals(1, service.findByGroup(2L).size());
        assertThrows(IllegalArgumentException.class, () -> service.assignToGroup(9999L, 1L));
    }

    @Test
    void rolesSeeAndEditDifferentThings() throws Exception {
        Student s = service.create(student("Иванов", "050101500123"));

        loginAs(Role.TEACHER, null);
        assertEquals(1, service.findAll().size());                       // преподаватель смотрит
        assertThrows(AccessDeniedException.class, () -> service.delete(s.getId()));   // но не меняет

        loginAs(Role.STUDENT, s.getId());
        assertTrue(service.findById(s.getId()).isPresent());             // свою запись видит
        assertThrows(AccessDeniedException.class, () -> service.findById(s.getId() + 1));
        assertThrows(AccessDeniedException.class, () -> service.findAll());
    }

    @Test
    void teacherServiceCreatesAndRejectsDuplicateIin() throws Exception {
        Teacher t = new Teacher("Сатыбалдиев", "Аскар", "Нурланович", "Информатика");
        t.setIin("800101300001");
        teacherService.create(t);
        assertEquals(1, teacherService.search("инфор").size());

        Teacher dup = new Teacher("Другой", "Тот", null, "Физика");
        dup.setIin("800101300001");
        assertThrows(DuplicateIinException.class, () -> teacherService.create(dup));

        Teacher noIin = new Teacher("Без", "Ииина", null, "Физика");
        assertThrows(ValidationException.class, () -> teacherService.create(noIin));

        loginAs(Role.TEACHER, null);
        assertThrows(AccessDeniedException.class, () -> teacherService.delete(t.getId()));
    }
}
