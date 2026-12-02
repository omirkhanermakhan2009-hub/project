package kz.ums.service;

import kz.ums.model.Grade;
import kz.ums.model.Semester;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GPA = Σ(баллы по шкале × кредиты) / Σ кредиты. Единственное место с этой формулой.
 * Только BigDecimal: у double 0.1 + 0.2 != 0.3, а в GPA нужна точность до сотых.
 */
public class GpaCalculator {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final GradeCalculator gradeCalculator;

    public GpaCalculator(GradeCalculator gradeCalculator) {
        this.gradeCalculator = gradeCalculator;
    }

    /** Кредиты курсов нужны для весов; курс без экзамена в расчёт не входит. Пустой список даёт 0.00. */
    public BigDecimal cumulativeGpa(List<Grade> grades, Map<Long, Integer> creditsByCourse) {
        BigDecimal weightedSum = BigDecimal.ZERO;
        int totalCredits = 0;
        for (Grade grade : grades) {
            GradeResult result = gradeCalculator.evaluate(grade);
            if (!result.complete()) {
                continue;
            }
            Integer credits = creditsByCourse.get(grade.getCourseId());
            if (credits == null) {
                throw new IllegalArgumentException("Не заданы кредиты курса " + grade.getCourseId());
            }
            weightedSum = weightedSum.add(result.points().multiply(BigDecimal.valueOf(credits)));
            totalCredits += credits;
        }
        if (totalCredits == 0) {
            return ZERO;
        }
        return round(weightedSum, totalCredits);
    }

    /** GPA по семестрам, семестры идут по порядку (LinkedHashMap запоминает порядок вставки). */
    public Map<Semester, BigDecimal> gpaBySemester(List<Grade> grades, Map<Long, Integer> creditsByCourse,
                                                   Map<Long, Semester> semestersById) {
        Map<Long, List<Grade>> bySemester = new LinkedHashMap<>();
        for (Grade grade : grades) {
            bySemester.computeIfAbsent(grade.getSemesterId(), id -> new ArrayList<>()).add(grade);
        }
        List<Semester> ordered = new ArrayList<>();
        for (Long semesterId : bySemester.keySet()) {
            Semester semester = semestersById.get(semesterId);
            if (semester == null) {
                throw new IllegalArgumentException("Семестр не найден: " + semesterId);
            }
            ordered.add(semester);
        }
        ordered.sort(Comparator.comparing(Semester::getStartDate));

        Map<Semester, BigDecimal> result = new LinkedHashMap<>();
        for (Semester semester : ordered) {
            result.put(semester, cumulativeGpa(bySemester.get(semester.getId()), creditsByCourse));
        }
        return result;
    }

    /** Деление с округлением до сотых: 3.335 → 3.34. */
    static BigDecimal round(BigDecimal sum, int divisor) {
        return sum.divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP);
    }
}
