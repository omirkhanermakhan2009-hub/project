package kz.ums.repository;

import kz.ums.exception.DuplicateIinException;
import kz.ums.model.Student;
import kz.ums.model.StudentStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentRepositoryTest {

    private RepositoryTestSupport support;
    private StudentRepository repo;

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        repo = new StudentRepository(support.db);
    }

    @AfterEach
    void tearDown() throws Exception {
        support.close();
    }

    private Student student(String last, String iin, Long group) {
        return new Student(last, "Иван", "Иванович", iin, group);
    }

    @Test
    void savesAndReadsStudentWithAllFields() throws Exception {
        Student s = student("Иванов", "050101500123", 1L);
        s.setBirthDate(LocalDate.of(2005, 1, 1));
        s.setEmail("ivan@example.kz");
        s.setStatus(StudentStatus.ACADEMIC_LEAVE);
        repo.save(s);
        assertNotNull(s.getId());

        Student read = repo.findById(s.getId()).orElseThrow();
        assertEquals("Иванов", read.getLastName());
        assertEquals(LocalDate.of(2005, 1, 1), read.getBirthDate());
        assertEquals(StudentStatus.ACADEMIC_LEAVE, read.getStatus());
        assertEquals(1L, read.getGroupId());
        assertEquals(s, read);   // равенство по id
    }

    @Test
    void duplicateIinThrowsDuplicateIinException() throws Exception {
        repo.save(student("Иванов", "050101500123", 1L));
        DuplicateIinException ex = assertThrows(DuplicateIinException.class,
                () -> repo.save(student("Петров", "050101500123", 1L)));
        assertEquals("050101500123", ex.getIin());
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void searchFindsByPartOfSurnameIgnoringCase() throws Exception {
        repo.save(student("Сатыбалдиев", "050101500001", 1L));
        repo.save(student("Иванов", "050101500002", 1L));

        List<Student> found = repo.search("тыбал");
        assertEquals(1, found.size());
        assertEquals("Сатыбалдиев", found.get(0).getLastName());
        assertEquals(1, repo.search("ТЫБАЛ").size());    // регистр не важен и у кириллицы
        assertEquals(2, repo.search("иванович").size()); // ищем и по отчеству, оно у обоих одинаковое
        assertEquals(1, repo.search("500002").size());   // поиск по ИИН
    }

    @Test
    void searchEscapesLikeWildcards() throws Exception {
        repo.save(student("Иванов", "050101500001", 1L));
        assertTrue(repo.search("%").isEmpty());   // «%» ищется как символ, а не «всё подряд»
        assertTrue(repo.search("_").isEmpty());
    }

    @Test
    void findsByGroupUpdatesAndDeletes() throws Exception {
        Student a = repo.save(student("Алиев", "050101500001", 1L));
        repo.save(student("Байжанов", "050101500002", 2L));
        assertEquals(1, repo.findByGroup(1L).size());

        a.setGroupId(2L);
        repo.update(a);
        assertEquals(2, repo.findByGroup(2L).size());

        repo.delete(a.getId());
        assertTrue(repo.findById(a.getId()).isEmpty());
    }
}
