package kz.ums.report;

import kz.ums.util.I18n;
import kz.ums.interfaces.GradeProvider;
import kz.ums.model.Course;
import kz.ums.model.Grade;
import kz.ums.model.Semester;
import kz.ums.service.GradeResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Статистика курса за семестр: средний итог, процент успевающих (итог 50 и выше) и
 * сколько каких букв. Считаются только завершённые оценки (экзамен сдан, итог есть).
 */
public class CourseStatsReport extends Report {

    private final Course course;
    private final Semester semester;
    private final GradeProvider grades;
    private final Function<Grade, GradeResult> evaluator;

    private BigDecimal average;
    private BigDecimal passPercent;
    private Map<String, Integer> letters = new LinkedHashMap<>();

    public CourseStatsReport(Course course, Semester semester, GradeProvider grades,
                             Function<Grade, GradeResult> evaluator) {
        super(I18n.format("report.course.title", course.getCode(), courseName(course), semester.toString()));
        this.course = course;
        this.semester = semester;
        this.grades = grades;
        this.evaluator = evaluator;
    }

    @Override
    public List<String> headers() {
        return List.of(I18n.get("report.col.indicator"), I18n.get("report.col.value"));
    }

    @Override
    protected List<List<String>> rows() {
        List<GradeResult> done = new ArrayList<>();
        for (Grade g : grades.findByCourseAndSemester(course.getId(), semester.getId())) {
            GradeResult r = evaluator.apply(g);
            if (r.complete()) {
                done.add(r);
            }
        }
        letters = countLetters(done);
        if (done.isEmpty()) {
            average = null;
            passPercent = null;
            return List.of(); // нет итогов — пустой отчёт, экран покажет «Нет данных»
        }

        BigDecimal sum = BigDecimal.ZERO;
        int passed = 0;
        for (GradeResult r : done) {
            sum = sum.add(r.total());
            if (r.total().compareTo(PASS_TOTAL) >= 0) {
                passed++;
            }
        }
        average = sum.divide(BigDecimal.valueOf(done.size()), 2, RoundingMode.HALF_UP);
        passPercent = BigDecimal.valueOf(passed * 100L)
                .divide(BigDecimal.valueOf(done.size()), 1, RoundingMode.HALF_UP);

        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(I18n.get("report.course.total"), String.valueOf(done.size())));
        rows.add(List.of(I18n.get("report.course.average"), format(average)));
        rows.add(List.of(I18n.get("report.course.pass"), passPercent.toPlainString()));
        for (Map.Entry<String, Integer> e : letters.entrySet()) {
            rows.add(List.of(I18n.format("report.course.letter", e.getKey()), e.getValue().toString()));
        }
        return rows;
    }

    /**
     * Буква → количество. LinkedHashMap хранит порядок вставки, а вставляем от лучшей
     * буквы к худшей (по баллам GPA), чтобы на графике A была слева, F справа.
     */
    private static Map<String, Integer> countLetters(List<GradeResult> done) {
        List<GradeResult> sorted = new ArrayList<>(done);
        sorted.sort((a, b) -> b.points().compareTo(a.points()));
        Map<String, Integer> map = new LinkedHashMap<>();
        for (GradeResult r : sorted) {
            map.merge(r.letter(), 1, Integer::sum);
        }
        return map;
    }

    /** null, если итогов нет. */
    public BigDecimal getAverage() {
        getResult();
        return average;
    }

    /** null, если итогов нет. */
    public BigDecimal getPassPercent() {
        getResult();
        return passPercent;
    }

    public Map<String, Integer> getLetterDistribution() {
        getResult();
        return new LinkedHashMap<>(letters);
    }

    @Override
    public Map<String, Number> chartData() {
        return new LinkedHashMap<>(getLetterDistribution());
    }
}
