package kz.ums.report;

import kz.ums.util.I18n;
import kz.ums.interfaces.GradeProvider;
import kz.ums.model.Student;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Рейтинг студентов по накопительному GPA (GPA считает модуль оценок, gpaOf).
 * При равном GPA студенты делят одно место («1, 2, 2, 4») и стоят по алфавиту.
 */
public class GpaRatingReport extends Report {

    /** Студент и его GPA — одна строка рейтинга. */
    private record Entry(Student student, BigDecimal gpa) {
    }

    private final List<Student> students;
    private final Map<Long, String> groupCodes;
    private final GradeProvider grades;
    private List<Entry> entries = List.of();

    /** scope — для заголовка («все группы» или код группы); groupCodes — id группы → код. */
    public GpaRatingReport(String scope, List<Student> students, Map<Long, String> groupCodes, GradeProvider grades) {
        super(I18n.format("report.rating.title", scope));
        this.students = List.copyOf(students);
        this.groupCodes = Map.copyOf(groupCodes);
        this.grades = grades;
    }

    @Override
    public List<String> headers() {
        return List.of(I18n.get("report.col.place"), I18n.get("report.col.student"), I18n.get("report.col.group"), "GPA");
    }

    @Override
    protected List<List<String>> rows() {
        List<Entry> list = new ArrayList<>();
        for (Student s : students) {
            list.add(new Entry(s, grades.gpaOf(s.getId())));
        }
        // сначала по GPA сверху вниз, при равенстве — по ФИО
        list.sort(Comparator.comparing(Entry::gpa, Comparator.reverseOrder())
                .thenComparing(Entry::student, BY_NAME));
        entries = list;

        List<List<String>> rows = new ArrayList<>();
        int place = 0;
        for (int i = 0; i < list.size(); i++) {
            // новое место, только если GPA отличается от предыдущего
            if (i == 0 || list.get(i).gpa().compareTo(list.get(i - 1).gpa()) != 0) {
                place = i + 1;
            }
            Student s = list.get(i).student();
            rows.add(List.of(String.valueOf(place), fullName(s), groupCode(s), format(list.get(i).gpa())));
        }
        return rows;
    }

    /** Средний GPA по группам для графика. TreeMap — группы идут по алфавиту. */
    @Override
    public Map<String, Number> chartData() {
        getResult();
        Map<String, List<BigDecimal>> byGroup = new TreeMap<>();
        for (Entry e : entries) {
            byGroup.computeIfAbsent(groupCode(e.student()), k -> new ArrayList<>()).add(e.gpa());
        }
        Map<String, Number> chart = new TreeMap<>();
        for (Map.Entry<String, List<BigDecimal>> e : byGroup.entrySet()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal gpa : e.getValue()) {
                sum = sum.add(gpa);
            }
            chart.put(e.getKey(), sum.divide(BigDecimal.valueOf(e.getValue().size()), 2, RoundingMode.HALF_UP));
        }
        return chart;
    }

    private String groupCode(Student s) {
        return s.getGroupId() == null ? NO_VALUE : groupCodes.getOrDefault(s.getGroupId(), NO_VALUE);
    }
}
