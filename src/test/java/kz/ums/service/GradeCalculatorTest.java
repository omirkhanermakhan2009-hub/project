package kz.ums.service;

import kz.ums.model.Grade;
import kz.ums.model.ScaleEntry;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradeCalculatorTest {

    /** Та же шкала, что в 02_people.sql. */
    static List<ScaleEntry> defaultScale() {
        return List.of(
                new ScaleEntry(95, 100, "A", new BigDecimal("4.00")),
                new ScaleEntry(90, 94, "A-", new BigDecimal("3.67")),
                new ScaleEntry(85, 89, "B+", new BigDecimal("3.33")),
                new ScaleEntry(80, 84, "B", new BigDecimal("3.00")),
                new ScaleEntry(75, 79, "B-", new BigDecimal("2.67")),
                new ScaleEntry(70, 74, "C+", new BigDecimal("2.33")),
                new ScaleEntry(65, 69, "C", new BigDecimal("2.00")),
                new ScaleEntry(60, 64, "C-", new BigDecimal("1.67")),
                new ScaleEntry(55, 59, "D+", new BigDecimal("1.33")),
                new ScaleEntry(50, 54, "D", new BigDecimal("1.00")),
                new ScaleEntry(0, 49, "F", new BigDecimal("0.00")));
    }

    private final GradeCalculator calc = GradeCalculator.fromConfig(new Properties(), defaultScale());

    private static Grade grade(Integer rk1, Integer rk2, Integer exam) {
        return new Grade(1L, 1L, 1L, rk1, rk2, exam);
    }

    @Test
    void totalIsWeightedSum() {
        // 0.3·80 + 0.3·70 + 0.4·90 = 24 + 21 + 36 = 81
        assertEquals(new BigDecimal("81.00"), calc.total(grade(80, 70, 90)));
        assertEquals(new BigDecimal("54.00"), calc.total(grade(50, 50, 60)));
        assertNull(calc.total(grade(80, 70, null)));   // без экзамена итога нет
    }

    @Test
    void scaleBoundariesUseWholePartOfScore() {
        assertEquals("A-", calc.scaleFor(new BigDecimal("94.99")).letter());   // ещё не A
        assertEquals("A", calc.scaleFor(new BigDecimal("95")).letter());
        assertEquals("A", calc.scaleFor(new BigDecimal("100")).letter());
        assertEquals("F", calc.scaleFor(new BigDecimal("49.99")).letter());
        assertEquals("D", calc.scaleFor(new BigDecimal("50.00")).letter());
        assertEquals("F", calc.scaleFor(BigDecimal.ZERO).letter());
    }

    @Test
    void evaluateGivesLetterPointsAndHandlesMissingExam() {
        GradeResult full = calc.evaluate(grade(80, 70, 90));
        assertEquals("B", full.letter());
        assertEquals(new BigDecimal("3.00"), full.points());
        assertTrue(full.complete());

        GradeResult noExam = calc.evaluate(grade(80, 70, null));
        assertFalse(noExam.complete());
        assertNull(noExam.letter());
        assertTrue(noExam.admitted());
    }

    @Test
    void admissionNeedsAveragePointsOfBothRkAtThreshold() {
        assertTrue(calc.isAdmitted(grade(40, 60, null)));    // среднее 50, граница включена
        assertFalse(calc.isAdmitted(grade(40, 59, null)));   // 49.5
        assertFalse(calc.isAdmitted(grade(90, null, null))); // нет РК2
    }

    @Test
    void weightsAreReadFromConfigAndMustSumToOne() {
        Properties props = new Properties();
        props.setProperty("grade.weight.rk1", "0.2");
        props.setProperty("grade.weight.rk2", "0.2");
        props.setProperty("grade.weight.exam", "0.6");
        GradeCalculator custom = GradeCalculator.fromConfig(props, defaultScale());
        assertEquals(new BigDecimal("89.80"), custom.total(grade(100, 100, 83)));   // 20 + 20 + 49.8

        props.setProperty("grade.weight.exam", "0.7");
        assertThrows(IllegalArgumentException.class, () -> GradeCalculator.fromConfig(props, defaultScale()));
    }

    // ---------- GPA: примеры посчитаны вручную ----------

    private final GpaCalculator gpa = new GpaCalculator(calc);

    private static Grade courseGrade(long course, Integer rk1, Integer rk2, Integer exam) {
        return new Grade(1L, course, 1L, rk1, rk2, exam);
    }

    @Test
    void gpaMatchesHandCalculation() {
        // курс 1: итог 100 → A 4.00, 3 кредита; курс 2: итог 81 → B 3.00, 4 кредита; курс 3: итог 54 → D 1.00, 2 кредита
        // (4.00·3 + 3.00·4 + 1.00·2) / 9 = 26 / 9 = 2.888… → 2.89
        List<Grade> grades = List.of(courseGrade(1, 100, 100, 100), courseGrade(2, 80, 70, 90), courseGrade(3, 50, 50, 60));
        Map<Long, Integer> credits = Map.of(1L, 3, 2L, 4, 3L, 2);
        assertEquals(new BigDecimal("2.89"), gpa.cumulativeGpa(grades, credits));
    }

    @Test
    void courseWithoutExamDoesNotCount() {
        List<Grade> grades = List.of(courseGrade(1, 100, 100, 100), courseGrade(2, 80, 80, null));
        assertEquals(new BigDecimal("4.00"), gpa.cumulativeGpa(grades, Map.of(1L, 3, 2L, 5)));
    }

    @Test
    void emptyListGivesZero() {
        assertEquals(new BigDecimal("0.00"), gpa.cumulativeGpa(List.of(), Map.of()));
    }

    @Test
    void roundsHalfUp() {
        assertEquals(new BigDecimal("3.34"), GpaCalculator.round(new BigDecimal("20.01"), 6));   // 3.335 → 3.34
        // A (4.00) и B- (2.67), по 3 кредита: (12 + 8.01) / 6 = 3.335 → 3.34
        List<Grade> grades = List.of(courseGrade(1, 100, 100, 100), courseGrade(2, 77, 77, 77));
        assertEquals(new BigDecimal("3.34"), gpa.cumulativeGpa(grades, Map.of(1L, 3, 2L, 3)));
    }
}
