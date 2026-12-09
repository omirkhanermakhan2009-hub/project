package kz.ums.report;

import kz.ums.util.I18n;
import kz.ums.interfaces.GradeProvider;
import kz.ums.model.Course;
import kz.ums.model.Grade;
import kz.ums.model.Student;
import kz.ums.service.GradeResult;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Группа риска: у студента итог ниже 50 хотя бы по одному курсу или GPA ниже порога.
 * Порог GPA — параметр; если не задан (null), берётся DEFAULT_GPA_THRESHOLD.
 */
public class RiskGroupReport extends Report {

    /** Порог по умолчанию (предварительно, уточнить у преподавателя). */
    public static final BigDecimal DEFAULT_GPA_THRESHOLD = new BigDecimal("2.00");

    private record Entry(Student student, BigDecimal gpa, String reason) {
    }

    private final List<Student> students;
    private final Map<Long, String> groupCodes;
    private final Map<Long, Course> courses;
    private final GradeProvider grades;
    private final Function<Grade, GradeResult> evaluator;
    private final BigDecimal threshold;

    public RiskGroupReport(String scope, List<Student> students, Map<Long, String> groupCodes,
                           Map<Long, Course> courses, GradeProvider grades,
                           Function<Grade, GradeResult> evaluator, BigDecimal threshold) {
        super(I18n.format("report.risk.title", scope,
                (threshold == null ? DEFAULT_GPA_THRESHOLD : threshold).toPlainString(), PASS_TOTAL.toPlainString()));
        this.students = List.copyOf(students);
        this.groupCodes = Map.copyOf(groupCodes);
        this.courses = Map.copyOf(courses);
        this.grades = grades;
        this.evaluator = evaluator;
        this.threshold = threshold == null ? DEFAULT_GPA_THRESHOLD : threshold;
    }

    @Override
    public List<String> headers() {
        return List.of(I18n.get("report.col.student"), I18n.get("report.col.group"), "GPA", I18n.get("report.col.reason"));
    }

    @Override
    protected List<List<String>> rows() {
        List<Entry> risky = new ArrayList<>();
        for (Student s : students) {
            List<String> reasons = new ArrayList<>();
            BigDecimal gpa = grades.gpaOf(s.getId());
            if (gpa.compareTo(threshold) < 0) {
                reasons.add("GPA " + format(gpa) + " < " + threshold.toPlainString());
            }
            for (Grade g : grades.findByStudent(s.getId())) {
                GradeResult r = evaluator.apply(g);
                // незавершённые оценки (экзамена ещё нет) не считаем — итога пока нет
                if (r.complete() && r.total().compareTo(PASS_TOTAL) < 0) {
                    reasons.add(I18n.format("report.risk.total", courseCode(g.getCourseId()), format(r.total())));
                }
            }
            if (!reasons.isEmpty()) {
                risky.add(new Entry(s, gpa, String.join("; ", reasons)));
            }
        }
        // самые слабые сверху
        risky.sort(Comparator.comparing(Entry::gpa).thenComparing(Entry::student, BY_NAME));

        List<List<String>> rows = new ArrayList<>();
        for (Entry e : risky) {
            Long groupId = e.student().getGroupId();
            rows.add(List.of(fullName(e.student()),
                    groupId == null ? NO_VALUE : groupCodes.getOrDefault(groupId, NO_VALUE),
                    format(e.gpa()), e.reason()));
        }
        return rows;
    }

    public BigDecimal getThreshold() {
        return threshold;
    }

    private String courseCode(Long courseId) {
        Course c = courses.get(courseId);
        return c == null ? I18n.format("report.risk.course", String.valueOf(courseId)) : c.getCode();
    }
}
