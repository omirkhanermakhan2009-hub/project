package kz.ums.service;

import kz.ums.database.DemoDataLoader;
import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.AuthenticationException;
import kz.ums.exception.DuplicateIinException;
import kz.ums.exception.InvalidGradeException;
import kz.ums.interfaces.CourseProvider;
import kz.ums.interfaces.SemesterProvider;
import kz.ums.model.Course;
import kz.ums.model.Grade;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.repository.GradeRepository;
import kz.ums.repository.GradeScaleRepository;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.repository.StudentRepository;
import kz.ums.repository.UserRepository;
import kz.ums.util.I18n;
import kz.ums.util.Pbkdf2PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Сценарий защиты «как программа обрабатывает неверные данные» (docs/bad-data-demo.md).
 * Каждый тест — один случай из документа и точный текст, который увидит пользователь.
 * Если сообщение в коде поменяется, тест упадёт и документ нужно будет обновить.
 */
class BadDataScenarioTest {

    private RepositoryTestSupport support;
    private Pbkdf2PasswordHasher hasher;
    private StudentRepository studentRepo;
    private StudentService students;
    private GradeService grades;
    private AuthService auth;

    @BeforeEach
    void setUp() throws Exception {
        I18n.setLanguage("ru");
        SessionContext.getInstance().clear();
        support = new RepositoryTestSupport();
        hasher = new Pbkdf2PasswordHasher();
        new DemoDataLoader(support.db, hasher).load();

        CourseProvider courses = new CourseProvider() {
            public List<Course> findAll() { return List.of(); }
            public Optional<Course> findById(Long id) {
                return Optional.of(new Course("C-" + id, "Курс", "Курс", 3, 1, 1, 0, "IT"));
            }
        };
        SemesterProvider semesters = new SemesterProvider() {
            public List<Semester> findAll() { return List.of(); }
            public Optional<Semester> findById(Long id) {
                Semester s = new Semester("2026-2027", 1, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 31), true);
                s.setId(id);
                return Optional.of(s);
            }
        };
        GradeCalculator calc = GradeCalculator.fromConfig(new Properties(), new GradeScaleRepository(support.db).findAll());
        grades = new GradeService(new GradeRepository(support.db), courses, semesters, calc, new GpaCalculator(calc));
        studentRepo = new StudentRepository(support.db);
        students = new StudentService(studentRepo, grades);
        auth = new AuthService(new UserRepository(support.db, hasher), hasher);
    }

    @AfterEach
    void tearDown() throws Exception {
        SessionContext.getInstance().clear();
        I18n.setLanguage("ru");
        support.close();
    }

    @Test
    void case1_emptyLastName() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Student().setLastName("   "));
        assertEquals("Фамилия не может быть пустой", e.getMessage());
    }

    @Test
    void case2_iinWithElevenDigits() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Student().setIin("06010150010"));
        assertEquals("ИИН должен состоять ровно из 12 цифр", e.getMessage());
    }

    @Test
    void case3_duplicateIin() throws Exception {
        auth.login("admin", "admin12345");
        Student copy = new Student("Копия", "Нурлан", null, "060101500101", 1L);   // ИИН демо-студента Алиева
        DuplicateIinException e = assertThrows(DuplicateIinException.class, () -> students.create(copy));
        assertEquals("Человек с ИИН 060101500101 уже есть в системе", e.getMessage());
    }

    @Test
    void case4_birthDateInFuture() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Student().setBirthDate(LocalDate.now().plusDays(1)));
        assertEquals("Дата рождения не может быть в будущем", e.getMessage());
    }

    @Test
    void case5_examScore101SavesNothing() throws Exception {
        auth.login("teacher1", "teacher12345");
        Long aliev = studentRepo.findByIin("060101500101").orElseThrow().getId();
        Long bekova = studentRepo.findByIin("060215600102").orElseThrow().getId();
        List<Grade> before = grades.findByCourseAndSemester(1L, 3L);

        List<Grade> gradebook = List.of(
                new Grade(aliev, 1L, 3L, 80, 76, 90),     // верная строка
                new Grade(bekova, 1L, 3L, 84, 80, 101));  // неверный экзамен
        InvalidGradeException e = assertThrows(InvalidGradeException.class, () -> grades.saveGradebook(gradebook));
        assertEquals("Балл «Экзамен» должен быть от 0 до 100, введено 101", e.getMessage());

        // ничего не записано: у Алиева экзамен по-прежнему пустой
        List<Grade> after = grades.findByCourseAndSemester(1L, 3L);
        assertEquals(before.size(), after.size());
        assertTrue(after.stream().allMatch(g -> g.getExam() == null));
    }

    @Test
    void case6_studentOpensSomeoneElsesGrades() throws Exception {
        auth.login("student1", "student12345");
        Long other = studentRepo.findByIin("060101500101").orElseThrow().getId();
        AccessDeniedException e = assertThrows(AccessDeniedException.class, () -> grades.findByStudent(other));
        assertEquals("Можно смотреть только свои оценки", e.getMessage());
    }

    @Test
    void case7_wrongPasswordFiveTimesLocksLogin() {
        for (int i = 1; i <= 5; i++) {
            AuthenticationException e = assertThrows(AuthenticationException.class, () -> auth.login("admin", "wrong"));
            assertEquals("Неверный логин или пароль", e.getMessage());
        }
        AuthenticationException locked = assertThrows(AuthenticationException.class,
                () -> auth.login("admin", "admin12345"));   // даже верный пароль
        assertEquals("Слишком много неудачных попыток. Повторите вход через 5 минут", locked.getMessage());
    }

    @Test
    void case8_csvWithOneBrokenRow() throws Exception {
        auth.login("admin", "admin12345");
        ImportResult result = students.importFromCsv(Path.of("docs/demo/students-with-error.csv"));
        assertEquals(2, result.imported());
        assertEquals(List.of("Строка 3: ИИН должен состоять ровно из 12 цифр"), result.errors());
        assertEquals("Импортировано записей: 2. Ошибок: 1.", I18n.format("students.import.result", 2, 1));
    }

    @Test
    void bonus_expelWithoutReason() throws Exception {
        auth.login("admin", "admin12345");
        Long id = studentRepo.findByIin("060101500101").orElseThrow().getId();
        kz.ums.exception.ValidationException e = assertThrows(kz.ums.exception.ValidationException.class,
                () -> students.changeStatus(id, kz.ums.model.StudentStatus.EXPELLED, ""));
        assertEquals("Для отчисления нужно указать причину", e.getMessage());
    }

    @Test
    void sameCasesInKazakh() throws Exception {
        I18n.setLanguage("kk");
        assertEquals("ЖСН дәл 12 цифрдан тұруы керек",
                assertThrows(IllegalArgumentException.class, () -> new Student().setIin("06010150010")).getMessage());
        assertEquals("Логин немесе құпия сөз қате",
                assertThrows(AuthenticationException.class, () -> auth.login("admin", "wrong")).getMessage());
    }
}
