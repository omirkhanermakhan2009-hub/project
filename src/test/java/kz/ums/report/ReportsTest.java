package kz.ums.report;

import kz.ums.exception.ReportExportException;
import kz.ums.interfaces.GradeProvider;
import kz.ums.interfaces.StudentProvider;
import kz.ums.model.Course;
import kz.ums.model.CourseAssignment;
import kz.ums.model.Grade;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.service.GradeResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Отчёты без базы, на заглушке GradeProvider. Итог в заглушке равен баллу за экзамен,
 * чтобы числа в тестах было легко проверить в уме. Настоящую формулу считает модуль оценок.
 */
class ReportsTest {

    /** Заглушка расчёта итога: итог = экзамен; A от 90, B от 75, C от 50, ниже — F. */
    private static final Function<Grade, GradeResult> EVALUATOR = g -> {
        if (g.getExam() == null) {
            return new GradeResult(null, null, null, true, false);
        }
        int total = g.getExam();
        String letter = total >= 90 ? "A" : total >= 75 ? "B" : total >= 50 ? "C" : "F";
        String points = total >= 90 ? "4.0" : total >= 75 ? "3.0" : total >= 50 ? "2.0" : "0.0";
        return new GradeResult(BigDecimal.valueOf(total), letter, new BigDecimal(points), true, true);
    };

    /** Заглушка модуля оценок: оценки и GPA задаются в тесте. */
    private static final class StubGrades implements GradeProvider {
        final List<Grade> all = new ArrayList<>();
        final Map<Long, BigDecimal> gpa = new HashMap<>();

        void grade(long studentId, long courseId, Integer exam) {
            all.add(new Grade(studentId, courseId, 1L, 30, 30, exam));
        }

        @Override
        public List<Grade> findByStudent(Long studentId) {
            return all.stream().filter(g -> g.getStudentId().equals(studentId)).toList();
        }

        @Override
        public List<Grade> findByCourseAndSemester(Long courseId, Long semesterId) {
            return all.stream().filter(g -> g.getCourseId().equals(courseId)
                    && g.getSemesterId().equals(semesterId)).toList();
        }

        @Override
        public BigDecimal gpaOf(Long studentId) {
            return gpa.getOrDefault(studentId, new BigDecimal("3.00"));
        }
    }

    private final StubGrades grades = new StubGrades();
    private final Course course = withId(new Course("CS101", "Бағдарламалау", "Программирование", 5, 30, 15, 15, "ИТ"), 1);
    private final StudentGroup group = withId(new StudentGroup("ИС-24", "ИС", 2024, null), 1);
    private final Semester semester = withId(new Semester("2030-2031", 1,
            LocalDate.of(2030, 9, 1), LocalDate.of(2030, 12, 25), true), 1);
    private final Map<Long, String> groupCodes = Map.of(1L, "ИС-24", 2L, "ВТ-24");

    private static <T extends kz.ums.model.BaseEntity> T withId(T entity, long id) {
        entity.setId(id);
        return entity;
    }

    private static Student student(long id, String lastName, long groupId) {
        Student s = new Student(lastName, "Тест", null, String.format("%012d", id), groupId);
        s.setId(id);
        return s;
    }

    private final List<Student> students = List.of(
            student(1, "Токтаров", 1), student(2, "Алиев", 1), student(3, "Ким", 2), student(4, "Бекова", 2));

    private final StudentProvider studentProvider = new StudentProvider() {
        @Override
        public List<Student> findAll() {
            return students;
        }

        @Override
        public Optional<Student> findById(Long id) {
            return students.stream().filter(s -> s.getId().equals(id)).findFirst();
        }

        @Override
        public List<Student> findByGroup(Long groupId) {
            return students.stream().filter(s -> s.getGroupId().equals(groupId)).toList();
        }

        @Override
        public void assignToGroup(Long studentId, Long groupId) {
        }
    };

    // ---------- статистика курса ----------

    @Test
    void courseStatsAverageAndPassPercentOnKnownData() {
        grades.grade(1, 1, 90);
        grades.grade(2, 1, 70);
        grades.grade(3, 1, 49);
        grades.grade(4, 1, 50);
        grades.grade(5, 1, null); // экзамена ещё нет — в статистику не входит

        CourseStatsReport report = new CourseStatsReport(course, semester, grades, EVALUATOR);
        report.generate();

        assertEquals(new BigDecimal("64.75"), report.getAverage());        // (90+70+49+50)/4
        assertEquals(new BigDecimal("75.0"), report.getPassPercent());     // 3 из 4 — от 50 и выше
        assertEquals(List.of("A", "C", "F"), new ArrayList<>(report.getLetterDistribution().keySet()));
        assertEquals(2, report.getLetterDistribution().get("C"));
        assertEquals(2, report.chartData().get("C"));
    }

    @Test
    void emptyReportHasNoRowsAndNoChart() {
        CourseStatsReport report = new CourseStatsReport(course, semester, grades, EVALUATOR);
        ReportResult result = report.generate();

        assertTrue(result.isEmpty());
        assertNull(report.getAverage());
        assertTrue(report.chartData().isEmpty());
        assertTrue(Report.toText(result).contains("Нет данных"));
    }

    // ---------- группа риска ----------

    @Test
    void riskGroupBoundary49IsRisk50IsNot() {
        grades.grade(1, 1, 49);
        grades.grade(2, 1, 50);

        ReportResult result = new RiskGroupReport("все", students.subList(0, 2), groupCodes, Map.of(1L, course),
                grades, EVALUATOR, null).generate();

        assertEquals(1, result.rows().size());
        assertEquals("Токтаров Тест", result.rows().get(0).get(0));
        assertTrue(result.rows().get(0).get(3).contains("CS101: итог 49.00"));
    }

    @Test
    void riskGroupGpaThresholdIsParameter() {
        grades.gpa.put(1L, new BigDecimal("1.99"));

        RiskGroupReport byDefault = new RiskGroupReport("все", students, groupCodes, Map.of(), grades, EVALUATOR, null);
        assertEquals(RiskGroupReport.DEFAULT_GPA_THRESHOLD, byDefault.getThreshold());
        assertEquals(1, byDefault.generate().rows().size());

        RiskGroupReport lower = new RiskGroupReport("все", students, groupCodes, Map.of(), grades, EVALUATOR,
                new BigDecimal("1.50"));
        assertTrue(lower.generate().isEmpty());
    }

    // ---------- рейтинг ----------

    @Test
    void ratingEqualGpaSharesPlaceAndGoesAlphabetically() {
        grades.gpa.put(1L, new BigDecimal("4.00")); // Токтаров
        grades.gpa.put(2L, new BigDecimal("3.50")); // Алиев
        grades.gpa.put(3L, new BigDecimal("3.50")); // Ким
        grades.gpa.put(4L, new BigDecimal("3.00")); // Бекова

        GpaRatingReport report = new GpaRatingReport("все группы", students, groupCodes, grades);
        List<List<String>> rows = report.generate().rows();

        assertEquals(List.of("1", "2", "2", "4"), rows.stream().map(r -> r.get(0)).toList());
        assertEquals(List.of("Токтаров Тест", "Алиев Тест", "Ким Тест", "Бекова Тест"),
                rows.stream().map(r -> r.get(1)).toList());
        // средний GPA по группам для графика: ИС-24 (4.00 и 3.50), ВТ-24 (3.50 и 3.00)
        assertEquals(new BigDecimal("3.75"), report.chartData().get("ИС-24"));
        assertEquals(new BigDecimal("3.25"), report.chartData().get("ВТ-24"));
    }

    // ---------- ведомость и нагрузка ----------

    @Test
    void gradeSheetListsGroupAlphabeticallyWithDashesForMissing() {
        grades.grade(1, 1, 80);
        // у Алиева оценки нет совсем

        List<List<String>> rows = new GroupGradeSheetReport(group, course, semester, studentProvider, grades,
                EVALUATOR).generate().rows();

        assertEquals(2, rows.size());
        assertEquals(List.of("1", "Алиев Тест", "—", "—", "—", "—", "—", "—"), rows.get(0));
        assertEquals(List.of("2", "Токтаров Тест", "30", "30", "80", "80.00", "B", "да"), rows.get(1));
    }

    @Test
    void teacherLoadHoursAndPercentOfRate() {
        Teacher t = new Teacher("Сатыбалдиев", "Аскар", null, "ИТ");
        t.setWeeklyHours(18);
        List<CourseAssignment> load = List.of(
                new CourseAssignment(course, group, 1L, semester, 1, 1, 1),  // 3 пары = 6 ч
                new CourseAssignment(course, withId(new StudentGroup("ВТ-24", "ВТ", 2024, null), 2), 1L,
                        semester, 2, 1, 0));                                  // 3 пары = 6 ч

        TeacherLoadReport report = new TeacherLoadReport(t, semester, load);
        ReportResult result = report.generate();

        assertEquals(12, report.getTotalHours());
        assertEquals(new BigDecimal("66.67"), report.getRatePercent());
        assertEquals("6", result.rows().get(0).get(5));
        assertTrue(result.footer().get(1).contains("66.67%"));

        t.setWeeklyHours(0);
        assertNull(report.getRatePercent(), "ставка не указана — делить на ноль нельзя");
    }

    // ---------- выгрузка ----------

    @Test
    void csvExportHasBomSemicolonsAndCyrillic(@TempDir Path dir) throws Exception {
        grades.grade(2, 1, 95);
        GroupGradeSheetReport report = new GroupGradeSheetReport(group, course, semester, studentProvider, grades,
                EVALUATOR);
        Path file = dir.resolve("ведомость.csv");
        report.exportCsv(file);

        byte[] bytes = Files.readAllBytes(file);
        assertEquals((byte) 0xEF, bytes[0]); // BOM UTF-8: EF BB BF — по нему Excel узнаёт кодировку
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        String text = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(text.contains("№;Студент;РК1;РК2;Экзамен;Итог;Буква;Допуск"), text);
        assertTrue(text.contains("1;Алиев Тест;30;30;95;95.00;A;да"), text);
    }

    @Test
    void txtExportAlignsColumns(@TempDir Path dir) throws Exception {
        grades.gpa.put(1L, new BigDecimal("4.00"));
        Report report = new GpaRatingReport("все группы", students, groupCodes, grades);
        Path file = dir.resolve("rating.txt");
        report.exportTxt(file);

        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        assertEquals("Рейтинг по GPA: все группы", lines.get(0));
        // колонка «Группа» начинается в одной и той же позиции в шапке и в строках
        int column = lines.get(3).indexOf("Группа");
        assertEquals("ИС-24", lines.get(5).substring(column, column + 5));
    }

    @Test
    void reportsSpeakKazakhWhenInterfaceIsKazakh() {
        kz.ums.util.I18n.setLanguage("kk");
        try {
            Report rating = new GpaRatingReport("барлық топтар", students, groupCodes, grades);
            assertEquals("GPA бойынша рейтинг: барлық топтар", rating.getResult().title());
            assertEquals(List.of("Орын", "Студент", "Топ", "GPA"), rating.headers());

            Report stats = new CourseStatsReport(course, semester, grades, EVALUATOR);
            assertTrue(stats.getResult().title().startsWith("Курс статистикасы: "), stats.getResult().title());
            assertTrue(stats.getResult().title().contains(course.getNameKk()), "название курса — казахское");
            assertTrue(Report.toText(new GpaRatingReport("x", List.of(), groupCodes, grades).getResult())
                    .contains("Деректер жоқ"), "пустой отчёт тоже на казахском");
        } finally {
            kz.ums.util.I18n.setLanguage("ru");
        }
    }

    @Test
    void exportToMissingFolderGivesReportExportException(@TempDir Path dir) {
        Path file = dir.resolve("нет-такой-папки").resolve("отчёт.csv");
        Report report = new CourseStatsReport(course, semester, grades, EVALUATOR);
        ReportExportException e = assertThrows(ReportExportException.class, () -> report.exportCsv(file));
        assertEquals(file, e.getFile());
    }

    // ---------- полиморфизм ----------

    @Test
    void allReportsWorkThroughOneLoop() {
        grades.grade(1, 1, 45);
        Teacher t = new Teacher("Нурпеисова", "Гульнара", null, "Математика");
        List<Report> reports = List.of(
                new GroupGradeSheetReport(group, course, semester, studentProvider, grades, EVALUATOR),
                new GpaRatingReport("все", students, groupCodes, grades),
                new RiskGroupReport("все", students, groupCodes, Map.of(1L, course), grades, EVALUATOR, null),
                new CourseStatsReport(course, semester, grades, EVALUATOR),
                new TeacherLoadReport(t, semester, List.of(new CourseAssignment(course, group, 1L, semester, 1, 0, 0))));

        for (Report report : reports) {
            // цикл не знает, какой отчёт перед ним: rows() у каждого свой
            ReportResult result = report.generate();
            assertTrue(!result.isEmpty(), report.getTitle());
            for (List<String> row : result.rows()) {
                assertEquals(report.headers().size(), row.size(), report.getTitle());
            }
        }
    }
}
