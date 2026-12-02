package kz.ums.model;

import kz.ums.interfaces.GradeProvider;
import kz.ums.util.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersonModelTest {

    private static final String IIN = "050101500123";

    private static Student student() {
        return new Student("Иванов", "Иван", "Иванович", IIN, 1L);
    }

    @Test
    void rejectsIinWithWrongLength() {
        assertThrows(IllegalArgumentException.class, () -> student().setIin("12345678901"));
        assertThrows(IllegalArgumentException.class, () -> student().setIin("12345678901a"));
    }

    @Test
    void rejectsBlankNames() {
        assertThrows(IllegalArgumentException.class, () -> new Student(" ", "Иван", null, IIN, 1L));
        assertThrows(IllegalArgumentException.class, () -> student().setFirstName(""));
    }

    @Test
    void rejectsFutureBirthDateAndBadEmail() {
        Student s = student();
        assertThrows(IllegalArgumentException.class, () -> s.setBirthDate(LocalDate.now().plusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> s.setEmail("not-an-email"));
        s.setEmail("ivan@example.kz");
        assertEquals("ivan@example.kz", s.getEmail());
    }

    @Test
    void polymorphicDescribeAndRole() {
        Teacher t = new Teacher("Сатыбалдиев", "Аскар", "Нурланович", "Информатика");
        t.setPosition("доцент");
        List<Person> people = List.of(
                student(),
                t,
                new Administrator("Омаров", "Берик", null, "040202500456", "Деканат"));

        StringBuilder out = new StringBuilder();
        for (Person p : people) {
            out.append(p.getRole()).append(": ").append(p.describe()).append('\n');
        }
        String text = out.toString();
        assertTrue(text.contains("STUDENT: Студент Иванов И.И."));
        assertTrue(text.contains("TEACHER: Преподаватель Сатыбалдиев А.Н., кафедра Информатика, доцент"));
        assertTrue(text.contains("ADMIN: Администратор Омаров Б., Деканат"));
    }

    @Test
    void equalsIsById() {
        Student a = student();
        Student b = student();
        assertFalse(a.equals(b));   // id ещё нет
        a.setId(5L);
        b.setId(5L);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void studentGradableUsesProvider() {
        Student s = student();
        s.setId(7L);
        assertEquals(new BigDecimal("0.00"), s.getGpa());
        assertTrue(s.getGrades().isEmpty());

        s.setGradeProvider(new GradeProvider() {
            public List<Grade> findByStudent(Long id) { return List.of(new Grade(id, 1L, 1L, 90, 90, 90)); }
            public List<Grade> findByCourseAndSemester(Long c, Long sem) { return List.of(); }
            public BigDecimal gpaOf(Long id) { return new BigDecimal("3.50"); }
        });
        assertEquals(new BigDecimal("3.50"), s.getGpa());
        assertEquals(1, s.getGrades().size());
    }

    @Test
    void userChecksPasswordThroughHasherAndRejectsBlankLogin() {
        PasswordHasher fake = new PasswordHasher() {
            public String hash(String password) { return "h:" + password; }
            public boolean verify(String password, String stored) { return stored.equals("h:" + password); }
        };
        User u = new User("admin", "h:secret", "salt", Role.ADMIN, 1L, fake);
        assertTrue(u.checkPassword("secret"));
        assertFalse(u.checkPassword("wrong"));
        assertFalse(u.checkPassword(null));
        assertEquals(Role.ADMIN, u.getRole());
        assertThrows(IllegalArgumentException.class, () -> new User(" ", "h", "s", Role.ADMIN, 1L, fake));
    }
}
