package kz.ums.report;

import kz.ums.util.I18n;
import kz.ums.interfaces.GradeProvider;
import kz.ums.interfaces.StudentProvider;
import kz.ums.model.Course;
import kz.ums.model.Grade;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.service.GradeResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Ведомость группы по курсу за семестр: РК1, РК2, экзамен, итог, буква, допуск. */
public class GroupGradeSheetReport extends Report {

    private final StudentGroup group;
    private final Course course;
    private final Semester semester;
    private final StudentProvider students;
    private final GradeProvider grades;
    private final Function<Grade, GradeResult> evaluator;

    /** evaluator — расчёт итога и буквы из модуля оценок лидера (GradeService::evaluate), сами не считаем. */
    public GroupGradeSheetReport(StudentGroup group, Course course, Semester semester, StudentProvider students,
                                 GradeProvider grades, Function<Grade, GradeResult> evaluator) {
        super(I18n.format("report.sheet.title", group.getCode(), course.getCode(), courseName(course), semester.toString()));

        this.group = group;
        this.course = course;
        this.semester = semester;
        this.students = students;
        this.grades = grades;
        this.evaluator = evaluator;
    }

    @Override
    public List<String> headers() {
        return List.of("№", I18n.get("report.col.student"), I18n.get("report.col.rk1"), I18n.get("report.col.rk2"),
                I18n.get("report.col.exam"), I18n.get("report.col.total"), I18n.get("report.col.letter"), I18n.get("report.col.admitted"));
    }

    @Override
    protected List<List<String>> rows() {
        // оценки курса раскладываем по студенту, чтобы не искать в списке для каждой строки
        Map<Long, Grade> byStudent = new HashMap<>();
        for (Grade g : grades.findByCourseAndSemester(course.getId(), semester.getId())) {
            byStudent.put(g.getStudentId(), g);
        }
        List<Student> list = new ArrayList<>(students.findByGroup(group.getId()));
        list.sort(BY_NAME);

        List<List<String>> rows = new ArrayList<>();
        int number = 1;
        for (Student s : list) {
            Grade g = byStudent.get(s.getId());
            if (g == null) {
                rows.add(List.of(String.valueOf(number++), fullName(s),
                        NO_VALUE, NO_VALUE, NO_VALUE, NO_VALUE, NO_VALUE, NO_VALUE));
                continue;
            }
            GradeResult r = evaluator.apply(g);
            rows.add(List.of(String.valueOf(number++), fullName(s),
                    format(g.getRk1()), format(g.getRk2()), format(g.getExam()),
                    format(r.total()), r.letter() == null ? NO_VALUE : r.letter(),
                    I18n.get(r.admitted() ? "report.yes" : "report.no")));
        }
        return rows;
    }
}
