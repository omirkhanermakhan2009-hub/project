package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.DuplicateCodeException;
import kz.ums.exception.EntityInUseException;
import kz.ums.model.Course;
import kz.ums.model.Role;
import kz.ums.repository.CourseRepository;
import kz.ums.repository.RepositoryTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static kz.ums.service.ReferenceTestSupport.loginAs;
import static kz.ums.service.ReferenceTestSupport.logout;
import static kz.ums.service.ReferenceTestSupport.sql;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** В базе заранее есть курсы C-1 (3 кр.) и C-2 (4 кр.), группа 1 и семестр 1 — их кладёт RepositoryTestSupport. */
class CourseServiceTest {

    private RepositoryTestSupport support;
    private CourseService service;

    @BeforeEach
    void setUp() throws Exception {
        support = new RepositoryTestSupport();
        service = new CourseService(new CourseRepository(support.db));
        loginAs(Role.ADMIN);
    }

    @AfterEach
    void tearDown() throws Exception {
        logout();
        support.close();
    }

    private Course course(String code, String kk, String ru, int credits) {
        return new Course(code, kk, ru, credits, 30, 15, 0, "ИТ");
    }

    @Test
    void createSavesAndFindsByCodeIgnoringCase() throws Exception {
        Course saved = service.create(course("CS101", "Бағдарламалау", "Программирование", 5));
        assertTrue(saved.getId() != null);
        Course found = service.findByCode("cs101").orElseThrow();
        assertEquals("Программирование", found.getNameRu());
        assertEquals(5, found.getCredits());
    }

    @Test
    void duplicateCodeIsRejected() throws Exception {
        service.create(course("CS101", "Атауы", "Название", 5));
        DuplicateCodeException e = assertThrows(DuplicateCodeException.class,
                () -> service.create(course("cs101", "Басқа", "Другой", 3)));
        assertEquals("CS101", e.getCode());
    }

    @Test
    void updateChangesFieldsAndKeepsId() throws Exception {
        Course c = service.create(course("CS101", "Атауы", "Название", 5));
        c.setCredits(6);
        c.setNameRu("Новое название");
        service.update(c);
        Course reloaded = service.findById(c.getId()).orElseThrow();
        assertEquals(6, reloaded.getCredits());
        assertEquals("Новое название", reloaded.getNameRu());
    }

    @Test
    void courseWithAssignmentCannotBeDeleted() throws Exception {
        Course used = service.create(course("CS101", "Атауы", "Название", 5));
        Course free = service.create(course("CS102", "Атауы 2", "Название 2", 3));
        sql(support.db, "INSERT INTO course_assignments (course_id, group_id, teacher_id, semester_id, lecture_pairs) "
                + "VALUES (" + used.getId() + ", 1, 1, 1, 1)");

        EntityInUseException e = assertThrows(EntityInUseException.class, () -> service.delete(used.getId()));
        assertEquals(1, e.getReferences());
        assertTrue(service.findById(used.getId()).isPresent(), "занятый курс должен остаться");

        service.delete(free.getId());
        assertTrue(service.findById(free.getId()).isEmpty());
    }

    @Test
    void searchFindsByKazakhRussianNameAndCode() throws Exception {
        service.create(course("MATH201", "Математикалық талдау", "Математический анализ", 5));
        service.create(course("HIST101", "Қазақстан тарихы", "История Казахстана", 3));

        assertEquals("HIST101", service.search("тарих").get(0).getCode());   // kk
        assertEquals("MATH201", service.search("АНАЛИЗ").get(0).getCode());  // ru, другой регистр
        assertEquals(1, service.search("math").size());                     // код
        assertEquals(4, service.search("  ").size());                       // пустой запрос — все (2 + 2 заранее)
    }

    @Test
    void sortByCreditsInBothDirections() throws Exception {
        service.create(course("A1", "А", "А", 5));
        service.create(course("B1", "Б", "Б", 1));
        List<Course> all = service.findAll(); // C-1 (3), C-2 (4), A1 (5), B1 (1)

        List<Course> asc = CourseService.sort(all, CourseService.SortField.CREDITS, true);
        assertEquals(List.of("B1", "C-1", "C-2", "A1"), asc.stream().map(Course::getCode).toList());

        List<Course> desc = CourseService.sort(all, CourseService.SortField.CREDITS, false);
        assertEquals("A1", desc.get(0).getCode());
        assertEquals("B1", all.get(3).getCode(), "исходный список не должен меняться");
    }

    @Test
    void sortByRussianNameUsesAlphabet() throws Exception {
        service.create(course("X1", "Я", "Яблоко", 3));
        service.create(course("X2", "Ё", "Ёлка", 3));
        service.create(course("X3", "А", "Арбуз", 3));
        List<Course> mine = service.search("X");
        List<Course> sorted = CourseService.sort(mine, CourseService.SortField.NAME_RU, true);
        // по кодам Unicode «Ё» оказалась бы раньше «А»; Collator ставит её после «Е»
        assertEquals(List.of("Арбуз", "Ёлка", "Яблоко"), sorted.stream().map(Course::getNameRu).toList());
    }

    @Test
    void onlyAdminCanChangeCourses() throws Exception {
        loginAs(Role.TEACHER);
        assertThrows(AccessDeniedException.class, () -> service.create(course("CS101", "А", "А", 3)));
        logout();
        assertThrows(AccessDeniedException.class, () -> service.delete(1L));
        // читать может любой
        assertEquals(2, service.findAll().size());
    }

    @Test
    void importCsvSkipsBadLinesAndKeepsGoodOnes(@TempDir Path dir) throws Exception {
        Path csv = dir.resolve("courses.csv");
        Files.writeString(csv, "﻿code;nameKk;nameRu;credits;lecture;practice;lab;department\n"
                + "CS101;Бағдарламалау;Программирование;5;30;15;15;ИТ\n"
                + "CS102;Желілер;Сети;много;30;15;0;ИТ\n"        // строка 3: не число
                + "cs101;Қайталау;Повтор;3;30;0;0;ИТ\n"          // строка 4: повтор кода в файле
                + "C-1;Бар;Уже есть;3;30;0;0;ИТ\n"               // строка 5: код уже в базе
                + "CS103;Аты;Название;0;30;0;0;ИТ\n"             // строка 6: кредиты вне 1–10
                + "CS104;Деректер қоры;Базы данных;4;30;15;0;ИТ\n",
                StandardCharsets.UTF_8);

        List<String> errors = service.importFromCsv(csv);

        assertEquals(4, errors.size(), errors.toString());
        assertTrue(errors.get(0).startsWith("Строка 3"));
        assertTrue(errors.get(1).startsWith("Строка 4"));
        assertTrue(service.findByCode("CS101").isPresent());
        assertTrue(service.findByCode("CS104").isPresent());
        assertEquals(4, service.findAll().size());
    }

    @Test
    void mapByIdContainsEveryCourse() throws Exception {
        Course c = service.create(course("CS101", "А", "А", 3));
        Map<Long, Course> map = service.mapById();
        assertEquals(3, map.size());
        assertEquals("CS101", map.get(c.getId()).getCode());
    }
}
