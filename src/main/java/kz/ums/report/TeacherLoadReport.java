package kz.ums.report;

import kz.ums.util.I18n;
import kz.ums.model.CourseAssignment;
import kz.ums.model.Semester;
import kz.ums.model.Teacher;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Нагрузка преподавателя за семестр по записям CourseAssignment.
 * Одна пара = 2 академических часа. Процент от ставки = часы в неделю / weeklyHours преподавателя.
 */
public class TeacherLoadReport extends Report {

    public static final int HOURS_PER_PAIR = 2;

    private final Teacher teacher;
    private final List<CourseAssignment> assignments;

    public TeacherLoadReport(Teacher teacher, Semester semester, List<CourseAssignment> assignments) {
        super(I18n.format("report.load.title", fullName(teacher), semester.toString()));
        this.teacher = teacher;
        this.assignments = List.copyOf(assignments);
    }

    @Override
    public List<String> headers() {
        return List.of(I18n.get("report.col.course"), I18n.get("report.col.group"), I18n.get("report.col.lectures"),
                I18n.get("report.col.practices"), I18n.get("report.col.labs"), I18n.get("report.col.hoursWeek"));
    }

    @Override
    protected List<List<String>> rows() {
        List<List<String>> rows = new ArrayList<>();
        for (CourseAssignment a : assignments) {
            rows.add(List.of(a.getCourse().getCode(), a.getGroup().getCode(),
                    String.valueOf(a.getLecturePairs()), String.valueOf(a.getPracticePairs()),
                    String.valueOf(a.getLabPairs()), String.valueOf(a.getTotalPairs() * HOURS_PER_PAIR)));
        }
        return rows;
    }

    /** Итоги — под таблицей, а не строкой в ней: так сортировка по колонке их не перемешает. */
    @Override
    protected List<String> footer() {
        String rate = teacher.getWeeklyHours() > 0
                ? I18n.format("report.load.rate", String.valueOf(teacher.getWeeklyHours()), format(getRatePercent()))
                : I18n.get("report.load.rateNone");
        return List.of(I18n.format("report.load.totalHours", String.valueOf(getTotalHours())), I18n.format("report.load.rateLine", rate));
    }

    public int getTotalHours() {
        int pairs = 0;
        for (CourseAssignment a : assignments) {
            pairs += a.getTotalPairs();
        }
        return pairs * HOURS_PER_PAIR;
    }

    /** Процент от ставки; null, если ставка не указана (иначе делили бы на ноль). */
    public BigDecimal getRatePercent() {
        if (teacher.getWeeklyHours() <= 0) {
            return null;
        }
        return BigDecimal.valueOf(getTotalHours() * 100L)
                .divide(BigDecimal.valueOf(teacher.getWeeklyHours()), 2, RoundingMode.HALF_UP);
    }
}
