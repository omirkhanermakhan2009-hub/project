package kz.ums.controller;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.util.StringConverter;
import kz.ums.AppContext;
import kz.ums.model.Course;
import kz.ums.model.Grade;
import kz.ums.model.Semester;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.service.GradeResult;
import kz.ums.util.I18n;
import kz.ums.view.Async;
import kz.ums.view.Dialogs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Ведомость оценок для преподавателя. Баллы вводит человек, а итог, букву и допуск считает GradeService:
 * в контроллере никаких формул нет.
 */
public class GradebookController {

    /** Одна строка таблицы: студент и три редактируемых балла (null — ещё не выставлен). */
    public static final class Row {
        private final Student student;
        private final ObjectProperty<Integer> rk1 = new SimpleObjectProperty<>();
        private final ObjectProperty<Integer> rk2 = new SimpleObjectProperty<>();
        private final ObjectProperty<Integer> exam = new SimpleObjectProperty<>();

        Row(Student student) {
            this.student = student;
        }

        Grade toGrade(long courseId, long semesterId) {
            return new Grade(student.getId(), courseId, semesterId, rk1.get(), rk2.get(), exam.get());
        }

        boolean isEmpty() {
            return rk1.get() == null && rk2.get() == null && exam.get() == null;
        }
    }

    /** Нецелый ввод превращается в -1: сервис отклонит его с понятным сообщением «от 0 до 100». */
    private static final StringConverter<Integer> SCORE_CONVERTER = new StringConverter<>() {
        @Override
        public String toString(Integer value) {
            return value == null ? "" : String.valueOf(value);
        }

        @Override
        public Integer fromString(String text) {
            if (text == null || text.isBlank()) {
                return null;
            }
            try {
                return Integer.valueOf(text.trim());
            } catch (NumberFormatException e) {
                return -1;
            }
        }
    };

    @FXML private ComboBox<Course> courseBox;
    @FXML private ComboBox<StudentGroup> groupBox;
    @FXML private ComboBox<Semester> semesterBox;
    @FXML private TableView<Row> table;
    @FXML private TableColumn<Row, String> studentColumn;
    @FXML private TableColumn<Row, Integer> rk1Column;
    @FXML private TableColumn<Row, Integer> rk2Column;
    @FXML private TableColumn<Row, Integer> examColumn;
    @FXML private TableColumn<Row, String> totalColumn;
    @FXML private TableColumn<Row, String> letterColumn;
    @FXML private TableColumn<Row, String> admissionColumn;
    @FXML private Button saveButton;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();
    private Course loadedCourse;
    private Semester loadedSemester;

    @FXML
    private void initialize() {
        courseBox.setConverter(converter(c -> I18n.isKazakh() ? c.getNameKk() : c.getNameRu()));
        groupBox.setConverter(converter(StudentGroup::getCode));
        semesterBox.setConverter(converter(s -> s.getAcademicYear() + " / " + s.getNumber()));

        try {
            courseBox.setItems(FXCollections.observableArrayList(ctx.courses.findAll()));
            groupBox.setItems(FXCollections.observableArrayList(ctx.groups.findAll()));
            List<Semester> semesters = ctx.semesters.findAll();
            semesterBox.setItems(FXCollections.observableArrayList(semesters));
            semesters.stream().filter(Semester::isCurrent).findFirst().ifPresent(semesterBox::setValue);
        } catch (RuntimeException e) {
            message(Dialogs.messageOf(e), true);
        }

        table.setPlaceholder(new Label(I18n.get("common.empty")));
        studentColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().student.getLastName() + " " + c.getValue().student.getFirstName()));
        setupScoreColumn(rk1Column, r -> r.rk1);
        setupScoreColumn(rk2Column, r -> r.rk2);
        setupScoreColumn(examColumn, r -> r.exam);

        // итог, буква и допуск пересчитываются сами, как только меняется любой из баллов
        totalColumn.setCellValueFactory(c -> {
            Row r = c.getValue();
            return Bindings.createStringBinding(() -> {
                GradeResult res = evaluate(r);
                return res.total() == null ? "" : res.total().toPlainString();
            }, r.rk1, r.rk2, r.exam);
        });
        letterColumn.setCellValueFactory(c -> {
            Row r = c.getValue();
            return Bindings.createStringBinding(() -> {
                GradeResult res = evaluate(r);
                return res.letter() == null ? "" : res.letter();
            }, r.rk1, r.rk2, r.exam);
        });
        admissionColumn.setCellValueFactory(c -> {
            Row r = c.getValue();
            return Bindings.createStringBinding(() -> {
                if (r.rk1.get() == null || r.rk2.get() == null) {
                    return "";
                }
                return I18n.get(evaluate(r).admitted() ? "gradebook.admitted" : "gradebook.notAdmitted");
            }, r.rk1, r.rk2);
        });
        message(I18n.get("gradebook.choose"), false);
    }

    @FXML
    private void onLoad() {
        Course course = courseBox.getValue();
        StudentGroup group = groupBox.getValue();
        Semester semester = semesterBox.getValue();
        if (course == null || group == null || semester == null) {
            message(I18n.get("gradebook.choose"), true);
            return;
        }
        Async.run(() -> buildRows(course, group, semester),
                rows -> {
                    loadedCourse = course;
                    loadedSemester = semester;
                    table.setItems(FXCollections.observableArrayList(rows));
                    saveButton.setDisable(rows.isEmpty());
                    hideMessage();
                },
                e -> message(Dialogs.messageOf(e), true));
    }

    /** Одним вызовом сохраняет всю ведомость; при неверном балле не записывается ничего. */
    @FXML
    private void onSave() {
        if (loadedCourse == null) {
            return;
        }
        List<Grade> gradebook = new ArrayList<>();
        for (Row row : table.getItems()) {
            if (!row.isEmpty()) {
                gradebook.add(row.toGrade(loadedCourse.getId(), loadedSemester.getId()));
            }
        }
        saveButton.setDisable(true);
        Async.run(() -> {
                    ctx.grades.saveGradebook(gradebook);
                    return gradebook.size();
                },
                count -> {
                    saveButton.setDisable(false);
                    message(I18n.get("gradebook.saved") + " (" + count + ")", false);
                },
                e -> {
                    saveButton.setDisable(false);
                    message(Dialogs.messageOf(e), true);
                });
    }

    private List<Row> buildRows(Course course, StudentGroup group, Semester semester) {
        List<Student> students = ctx.students.findByGroup(group.getId());
        Map<Long, Grade> byStudent = new HashMap<>();
        for (Grade g : ctx.grades.findByCourseAndSemester(course.getId(), semester.getId())) {
            byStudent.put(g.getStudentId(), g);
        }
        List<Row> rows = new ArrayList<>();
        for (Student s : students) {
            Row row = new Row(s);
            Grade g = byStudent.get(s.getId());
            if (g != null) {
                row.rk1.set(g.getRk1());
                row.rk2.set(g.getRk2());
                row.exam.set(g.getExam());
            }
            rows.add(row);
        }
        return rows;
    }

    private GradeResult evaluate(Row row) {
        return ctx.grades.evaluate(row.toGrade(0L, 0L));   // для расчёта id курса и семестра не нужны
    }

    private static void setupScoreColumn(TableColumn<Row, Integer> column, Function<Row, ObjectProperty<Integer>> property) {
        column.setCellValueFactory(c -> property.apply(c.getValue()));
        column.setCellFactory(TextFieldTableCell.forTableColumn(SCORE_CONVERTER));
        column.setEditable(true);
    }

    private static <T> StringConverter<T> converter(Function<T, String> toText) {
        return new StringConverter<>() {
            @Override public String toString(T item) { return item == null ? "" : toText.apply(item); }
            @Override public T fromString(String s) { return null; }
        };
    }

    private void message(String text, boolean isError) {
        messageLabel.getStyleClass().setAll(isError ? "error-text" : "success-text");
        messageLabel.setText(text);
        messageLabel.setManaged(true);
        messageLabel.setVisible(true);
    }

    private void hideMessage() {
        messageLabel.setManaged(false);
        messageLabel.setVisible(false);
    }
}
