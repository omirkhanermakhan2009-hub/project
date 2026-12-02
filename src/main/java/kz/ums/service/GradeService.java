package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.InvalidGradeException;
import kz.ums.interfaces.CourseProvider;
import kz.ums.interfaces.GradeProvider;
import kz.ums.interfaces.SemesterProvider;
import kz.ums.model.Grade;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.Semester;
import kz.ums.model.User;
import kz.ums.repository.GradeRepository;
import kz.ums.util.I18n;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Работа с оценками: ввод с проверкой, выписка, GPA. Сами формулы живут в GradeCalculator и GpaCalculator,
 * здесь только правила доступа, проверка диапазона и сборка данных.
 */
public class GradeService implements GradeProvider {

    private final GradeRepository grades;
    private final CourseProvider courses;
    private final SemesterProvider semesters;
    private final GradeCalculator gradeCalculator;
    private final GpaCalculator gpaCalculator;

    public GradeService(GradeRepository grades, CourseProvider courses, SemesterProvider semesters,
                        GradeCalculator gradeCalculator, GpaCalculator gpaCalculator) {
        this.grades = grades;
        this.courses = courses;
        this.semesters = semesters;
        this.gradeCalculator = gradeCalculator;
        this.gpaCalculator = gpaCalculator;
    }

    // ---------- ввод оценок (право EDIT_GRADES: TEACHER и ADMIN) ----------

    /** Выставляет или исправляет одну оценку (студент, курс, семестр определяют запись). */
    public void setGrade(Grade grade) throws InvalidGradeException {
        AccessPolicy.require(Permission.EDIT_GRADES);
        validate(grade);
        grades.saveAll(List.of(grade));
    }

    /**
     * Сохраняет ведомость целиком. Сначала проверяются все оценки: если хоть одна неверна,
     * не записывается ни одна. Сама запись идёт одной транзакцией.
     */
    public void saveGradebook(List<Grade> gradebook) throws InvalidGradeException {
        AccessPolicy.require(Permission.EDIT_GRADES);
        for (Grade grade : gradebook) {
            validate(grade);
        }
        grades.saveAll(gradebook);
    }

    /** Итог, буква и допуск для показа в таблице. Только расчёт, права не нужны. */
    public GradeResult evaluate(Grade grade) {
        return gradeCalculator.evaluate(grade);
    }

    // ---------- чтение: преподаватель и админ видят всё, студент только своё ----------

    @Override
    public List<Grade> findByStudent(Long studentId) {
        requireAccessTo(studentId);
        return grades.findByStudent(studentId);
    }

    @Override
    public List<Grade> findByCourseAndSemester(Long courseId, Long semesterId) {
        requireStaff();
        return grades.findByCourseAndSemester(courseId, semesterId);
    }

    /** Накопительный GPA студента. */
    @Override
    public BigDecimal gpaOf(Long studentId) {
        requireAccessTo(studentId);
        List<Grade> list = grades.findByStudent(studentId);
        return gpaCalculator.cumulativeGpa(list, creditsFor(list));
    }

    /** Выписка: оценки по семестрам, семестры по порядку. */
    public Map<Semester, List<Grade>> getTranscript(Long studentId) {
        requireAccessTo(studentId);
        List<Grade> list = grades.findByStudent(studentId);
        Map<Long, Semester> byId = semestersFor(list);

        List<Semester> ordered = new ArrayList<>(byId.values());
        ordered.sort((a, b) -> a.getStartDate().compareTo(b.getStartDate()));

        Map<Semester, List<Grade>> transcript = new LinkedHashMap<>();
        for (Semester semester : ordered) {
            transcript.put(semester, new ArrayList<>());
        }
        for (Grade grade : list) {
            transcript.get(byId.get(grade.getSemesterId())).add(grade);
        }
        return transcript;
    }

    /** GPA каждого семестра. */
    public Map<Semester, BigDecimal> gpaBySemester(Long studentId) {
        requireAccessTo(studentId);
        List<Grade> list = grades.findByStudent(studentId);
        return gpaCalculator.gpaBySemester(list, creditsFor(list), semestersFor(list));
    }

    // ---------- вспомогательное ----------

    private static void validate(Grade g) throws InvalidGradeException {
        // названия полей берём с экрана ведомости, чтобы сообщение было на языке интерфейса
        check(I18n.get("gradebook.col.rk1"), g.getRk1());
        check(I18n.get("gradebook.col.rk2"), g.getRk2());
        check(I18n.get("gradebook.col.exam"), g.getExam());
    }

    private static void check(String name, Integer value) throws InvalidGradeException {
        if (value != null && (value < 0 || value > 100)) {
            throw new InvalidGradeException(name, value);
        }
    }

    private static void requireStaff() {
        if (!AccessPolicy.can(Permission.EDIT_GRADES) && !AccessPolicy.can(Permission.VIEW_REPORTS)) {
            throw new AccessDeniedException(I18n.format("err.access.denied", Permission.VIEW_REPORTS.name()));
        }
    }

    /** Свои оценки видит студент, любые — преподаватель и админ. Чужие оценки студенту недоступны. */
    private static void requireAccessTo(Long studentId) {
        if (AccessPolicy.can(Permission.EDIT_GRADES) || AccessPolicy.can(Permission.VIEW_REPORTS)) {
            return;
        }
        User user = SessionContext.getInstance().getCurrentUser();
        boolean own = user != null && user.getRole() == Role.STUDENT && studentId != null
                && studentId.equals(user.getPersonId()) && AccessPolicy.can(Permission.VIEW_OWN_GRADES);
        if (!own) {
            throw new AccessDeniedException(I18n.get("err.access.ownGrades"));
        }
    }

    private Map<Long, Integer> creditsFor(List<Grade> list) {
        Map<Long, Integer> credits = new HashMap<>();
        for (Grade grade : list) {
            credits.computeIfAbsent(grade.getCourseId(), id -> courses.findById(id)
                    .orElseThrow(() -> new IllegalStateException("Курс не найден: " + id))
                    .getCredits());
        }
        return credits;
    }

    private Map<Long, Semester> semestersFor(List<Grade> list) {
        Map<Long, Semester> byId = new LinkedHashMap<>();
        for (Grade grade : list) {
            byId.computeIfAbsent(grade.getSemesterId(), id -> semesters.findById(id)
                    .orElseThrow(() -> new IllegalStateException("Семестр не найден: " + id)));
        }
        return byId;
    }
}
