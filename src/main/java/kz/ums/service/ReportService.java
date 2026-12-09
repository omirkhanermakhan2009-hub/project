package kz.ums.service;

import kz.ums.util.I18n;
import kz.ums.exception.AccessDeniedException;
import kz.ums.interfaces.CourseProvider;
import kz.ums.interfaces.GradeProvider;
import kz.ums.interfaces.GroupProvider;
import kz.ums.interfaces.SemesterProvider;
import kz.ums.interfaces.StudentProvider;
import kz.ums.interfaces.TeacherProvider;
import kz.ums.model.Course;
import kz.ums.model.CourseAssignment;
import kz.ums.model.Grade;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.model.User;
import kz.ums.report.CourseStatsReport;
import kz.ums.report.GpaRatingReport;
import kz.ums.report.GroupGradeSheetReport;
import kz.ums.report.Report;
import kz.ums.report.ReportResult;
import kz.ums.report.RiskGroupReport;
import kz.ums.report.TeacherLoadReport;
import kz.ums.repository.CourseAssignmentRepository;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Отчёты: один метод на отчёт. Здесь проверяются права и собираются параметры, а строки
 * отчёта собирает сам отчёт (шаблонный метод Report.generate). Каждый метод возвращает
 * уже сформированный Report: экран берёт getResult() для таблицы, chartData() для графика
 * и exportCsv/exportTxt для выгрузки.
 *
 * Права: VIEW_REPORTS есть у ADMIN и TEACHER. ADMIN видит всё. TEACHER — только «свои»
 * курсы и группы, то есть те, что есть в его нагрузке (course_assignments), и только свою нагрузку.
 */
public class ReportService {

    private final GradeProvider grades;
    private final Function<Grade, GradeResult> evaluator;
    private final StudentProvider students;
    private final TeacherProvider teachers;
    private final CourseProvider courses;
    private final GroupProvider groups;
    private final SemesterProvider semesters;
    private final CourseAssignmentRepository assignments;

    /**
     * evaluator — расчёт итога и буквы из модуля оценок (в AppContext это grades::evaluate).
     * Отчёты его только вызывают: формулу итога и GPA не дублируем.
     */
    public ReportService(GradeProvider grades, Function<Grade, GradeResult> evaluator, StudentProvider students,
                         TeacherProvider teachers, CourseProvider courses, GroupProvider groups,
                         SemesterProvider semesters, CourseAssignmentRepository assignments) {
        this.grades = grades;
        this.evaluator = evaluator;
        this.students = students;
        this.teachers = teachers;
        this.courses = courses;
        this.groups = groups;
        this.semesters = semesters;
        this.assignments = assignments;
    }

    // ---------- пять отчётов ----------

    /** Ведомость группы по курсу за семестр. Преподаватель — только если ведёт этот курс у этой группы. */
    public GroupGradeSheetReport groupGradeSheet(Long groupId, Long courseId, Long semesterId) {
        AccessPolicy.require(Permission.VIEW_REPORTS);
        if (isTeacher() && myAssignments().stream().noneMatch(a -> a.getGroup().getId().equals(groupId)
                && a.getCourse().getId().equals(courseId) && a.getSemester().getId().equals(semesterId))) {
            throw new AccessDeniedException(I18n.get("err.report.ownSheets"));
        }
        GroupGradeSheetReport report = new GroupGradeSheetReport(group(groupId), course(courseId),
                semester(semesterId), students, grades, evaluator);
        report.generate();
        return report;
    }

    /** Средний балл, процент успевающих и буквы по курсу. Преподаватель — только свой курс. */
    public CourseStatsReport courseStats(Long courseId, Long semesterId) {
        AccessPolicy.require(Permission.VIEW_REPORTS);
        if (isTeacher() && myAssignments().stream().noneMatch(a -> a.getCourse().getId().equals(courseId)
                && a.getSemester().getId().equals(semesterId))) {
            throw new AccessDeniedException(I18n.get("err.report.ownStats"));
        }
        CourseStatsReport report = new CourseStatsReport(course(courseId), semester(semesterId), grades, evaluator);
        report.generate();
        return report;
    }

    /** Рейтинг по GPA. groupId == null — все группы (у преподавателя — все его группы). */
    public GpaRatingReport gpaRating(Long groupId) {
        AccessPolicy.require(Permission.VIEW_REPORTS);
        GpaRatingReport report = new GpaRatingReport(scope(groupId), studentsIn(groupId), groupCodes(), grades);
        report.generate();
        return report;
    }

    /** Группа риска. threshold == null — порог по умолчанию (RiskGroupReport.DEFAULT_GPA_THRESHOLD). */
    public RiskGroupReport riskGroup(Long groupId, BigDecimal threshold) {
        AccessPolicy.require(Permission.VIEW_REPORTS);
        if (threshold != null && threshold.signum() < 0) {
            throw new IllegalArgumentException(I18n.get("err.report.threshold"));
        }
        Map<Long, Course> courseById = new HashMap<>();
        for (Course c : courses.findAll()) {
            courseById.put(c.getId(), c);
        }
        RiskGroupReport report = new RiskGroupReport(scope(groupId), studentsIn(groupId), groupCodes(),
                courseById, grades, evaluator, threshold);
        report.generate();
        return report;
    }

    /** Нагрузка преподавателя за семестр. Преподаватель видит только свою. */
    public TeacherLoadReport teacherLoad(Long teacherId, Long semesterId) {
        AccessPolicy.require(Permission.VIEW_REPORTS);
        if (isTeacher() && !teacherId.equals(currentUser().getPersonId())) {
            throw new AccessDeniedException(I18n.get("err.report.ownLoad"));
        }
        Teacher teacher = teachers.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException(I18n.format("err.notFound.teacher", String.valueOf(teacherId))));
        TeacherLoadReport report = new TeacherLoadReport(teacher, semester(semesterId),
                assignments.findByTeacher(teacherId, semesterId));
        report.generate();
        return report;
    }

    /**
     * Все пять отчётов разом (для админа: «выгрузить всё за семестр»). Возвращает List<Report> —
     * экран или выгрузка обходят его одним циклом, не зная, какой отчёт перед ними.
     */
    public List<Report> semesterPack(Long groupId, Long courseId, Long semesterId, Long teacherId) {
        // право «смотреть отчёты» есть и у преподавателя, но весь пакет (все группы и все преподаватели) — только админу
        AccessPolicy.require(Permission.VIEW_REPORTS);
        if (SessionContext.getInstance().getRole() != Role.ADMIN) {
            throw new AccessDeniedException(I18n.get("err.report.pack"));
        }
        return List.of(groupGradeSheet(groupId, courseId, semesterId), courseStats(courseId, semesterId),
                gpaRating(groupId), riskGroup(groupId, null), teacherLoad(teacherId, semesterId));
    }

    // ---------- сортировка по колонке ----------

    /**
     * Сортирует строки по колонке. Числа («9», «85.50», «12.5») сравниваются как числа, а не как
     * текст (иначе «9» оказалось бы после «85»), текст — по русскому алфавиту. Пустые «—» всегда внизу.
     */
    public static ReportResult sort(ReportResult result, int column, boolean ascending) {
        if (column < 0 || column >= result.headers().size()) {
            throw new IllegalArgumentException(I18n.format("err.report.column", String.valueOf(column)));
        }
        Comparator<List<String>> byCell = (a, b) -> compareCells(a.get(column), b.get(column));
        if (!ascending) {
            byCell = byCell.reversed();
        }
        List<List<String>> rows = new ArrayList<>(result.rows());
        rows.sort(Comparator.comparing((List<String> row) -> Report.NO_VALUE.equals(row.get(column)))
                .thenComparing(byCell));
        return result.withRows(rows);
    }

    private static final Collator RU = Collator.getInstance(Locale.forLanguageTag("ru"));

    /** Сравнение двух ячеек отчёта: числа как числа, текст по русскому алфавиту (нужно и таблице на экране). */
    public static int compareCells(String a, String b) {
        BigDecimal x = number(a);
        BigDecimal y = number(b);
        if (x != null && y != null) {
            return x.compareTo(y);
        }
        return RU.compare(a, b);
    }

    private static BigDecimal number(String text) {
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---------- вспомогательное ----------

    private static User currentUser() {
        return SessionContext.getInstance().getCurrentUser();
    }

    private static boolean isTeacher() {
        return SessionContext.getInstance().getRole() == Role.TEACHER;
    }

    private List<CourseAssignment> myAssignments() {
        Long me = currentUser().getPersonId();
        return me == null ? List.of() : assignments.findByTeacher(me);
    }

    /** Студенты одной группы или всех; преподаватель получает только студентов своих групп. */
    private List<Student> studentsIn(Long groupId) {
        if (!isTeacher()) {
            return groupId == null ? students.findAll() : students.findByGroup(groupId);
        }
        Set<Long> myGroups = new HashSet<>();
        for (CourseAssignment a : myAssignments()) {
            myGroups.add(a.getGroup().getId());
        }
        if (groupId != null) {
            if (!myGroups.contains(groupId)) {
                throw new AccessDeniedException(I18n.get("err.report.ownGroups"));
            }
            return students.findByGroup(groupId);
        }
        List<Student> list = new ArrayList<>();
        for (Long id : myGroups) {
            list.addAll(students.findByGroup(id));
        }
        return list;
    }

    private Map<Long, String> groupCodes() {
        Map<Long, String> codes = new HashMap<>();
        for (StudentGroup g : groups.findAll()) {
            codes.put(g.getId(), g.getCode());
        }
        return codes;
    }

    private String scope(Long groupId) {
        if (groupId != null) {
            return group(groupId).getCode();
        }
        return I18n.get(isTeacher() ? "report.scope.mine" : "report.scope.all");
    }

    private StudentGroup group(Long id) {
        return groups.findById(id).orElseThrow(() -> new IllegalArgumentException(I18n.format("err.notFound.group", String.valueOf(id))));
    }

    private Course course(Long id) {
        return courses.findById(id).orElseThrow(() -> new IllegalArgumentException(I18n.format("err.notFound.course", String.valueOf(id))));
    }

    private Semester semester(Long id) {
        return semesters.findById(id).orElseThrow(() -> new IllegalArgumentException(I18n.format("err.notFound.semester", String.valueOf(id))));
    }
}
