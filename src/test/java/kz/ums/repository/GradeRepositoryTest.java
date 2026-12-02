package kz.ums.repository;

import kz.ums.exception.DataAccessException;
import kz.ums.model.Grade;
import kz.ums.model.Student;
import kz.ums.model.User;
import kz.ums.model.Role;
import kz.ums.util.PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradeRepositoryTest {

    private RepositoryTestSupport support;
    private GradeRepository grades;
    private long studentId;

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        grades = new GradeRepository(support.db);
        studentId = new StudentRepository(support.db)
                .save(new Student("Иванов", "Иван", null, "050101500123", 1L)).getId();
    }

    @AfterEach
    void tearDown() throws Exception {
        support.close();
    }

    @Test
    void saveAllWritesWholeGradebookAndUpdatesOnSecondSave() {
        grades.saveAll(List.of(new Grade(studentId, 1L, 1L, 80, 70, null),
                new Grade(studentId, 2L, 1L, 90, 95, 100)));
        assertEquals(2, grades.findByStudent(studentId).size());

        grades.saveAll(List.of(new Grade(studentId, 1L, 1L, 80, 70, 60)));   // дописали экзамен
        Grade first = grades.findByCourseAndSemester(1L, 1L).get(0);
        assertEquals(60, first.getExam());
        assertEquals(2, grades.findByStudent(studentId).size());   // дубликата нет
    }

    @Test
    void saveAllRollsBackEverythingOnError() {
        List<Grade> gradebook = List.of(
                new Grade(studentId, 1L, 1L, 80, 70, 60),
                new Grade(studentId, 2L, 1L, 101, 70, 60));   // 101 нарушает CHECK 0..100
        assertThrows(DataAccessException.class, () -> grades.saveAll(gradebook));
        assertTrue(grades.findByStudent(studentId).isEmpty());   // первая оценка тоже откатилась
    }

    @Test
    void emptyScoresStayNull() {
        grades.saveAll(List.of(new Grade(studentId, 1L, 1L, 50, null, null)));
        Grade g = grades.findByStudent(studentId).get(0);
        assertEquals(50, g.getRk1());
        assertNull(g.getRk2());
        assertNull(g.getExam());
    }

    @Test
    void userRepositoryFindsByLoginAndRejectsDuplicateLogin() {
        PasswordHasher fake = new PasswordHasher() {
            public String hash(String p) { return "h:" + p; }
            public boolean verify(String p, String stored) { return stored.equals("h:" + p); }
        };
        UserRepository users = new UserRepository(support.db, fake);
        users.save(new User("admin", "h:secret", "salt", Role.ADMIN, null, fake));

        User found = users.findByLogin("admin").orElseThrow();
        assertEquals(Role.ADMIN, found.getRole());
        assertTrue(found.checkPassword("secret"));
        assertTrue(users.findByLogin("nobody").isEmpty());
        assertThrows(DataAccessException.class,
                () -> users.save(new User("admin", "h:x", "s", Role.STUDENT, null, fake)));
    }
}
