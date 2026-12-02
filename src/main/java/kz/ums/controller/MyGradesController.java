package kz.ums.controller;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.stage.FileChooser;
import kz.ums.AppContext;
import kz.ums.model.Course;
import kz.ums.model.Grade;
import kz.ums.model.Semester;
import kz.ums.model.User;
import kz.ums.service.GradeResult;
import kz.ums.service.SessionContext;
import kz.ums.util.CsvExporter;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** «Мои оценки» для студента: оценки по семестрам, GPA семестров и накопительный, экспорт в CSV. */
public class MyGradesController {

    /** Готовая к показу строка таблицы. */
    private record Line(String semester, String course, String rk1, String rk2, String exam,
                        String total, String letter, String points) {
        String[] toArray() {
            return new String[]{semester, course, rk1, rk2, exam, total, letter, points};
        }
    }

    @FXML private Label gpaLabel;
    @FXML private FlowPane semesterChips;
    @FXML private TableView<Line> table;
    @FXML private TableColumn<Line, String> semesterColumn;
    @FXML private TableColumn<Line, String> courseColumn;
    @FXML private TableColumn<Line, String> rk1Column;
    @FXML private TableColumn<Line, String> rk2Column;
    @FXML private TableColumn<Line, String> examColumn;
    @FXML private TableColumn<Line, String> totalColumn;
    @FXML private TableColumn<Line, String> letterColumn;
    @FXML private TableColumn<Line, String> pointsColumn;
    @FXML private Button exportButton;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();

    @FXML
    private void initialize() {
        bind(semesterColumn, Line::semester);
        bind(courseColumn, Line::course);
        bind(rk1Column, Line::rk1);
        bind(rk2Column, Line::rk2);
        bind(examColumn, Line::exam);
        bind(totalColumn, Line::total);
        bind(letterColumn, Line::letter);
        bind(pointsColumn, Line::points);

        User user = SessionContext.getInstance().getCurrentUser();
        if (user == null || user.getPersonId() == null) {
            message(I18n.get("err.noPerson"), true);
            exportButton.setDisable(true);
            return;
        }
        try {
            load(user.getPersonId());
        } catch (RuntimeException e) {
            message(Dialogs.messageOf(e), true);
        }
    }

    private void load(Long studentId) {
        Map<Long, Course> courses = new HashMap<>();
        for (Course c : ctx.courses.findAll()) {
            courses.put(c.getId(), c);
        }

        List<Line> lines = new ArrayList<>();
        Set<Semester> withResults = new HashSet<>();   // семестры, где уже есть хоть один итог
        Map<Semester, List<Grade>> transcript = ctx.grades.getTranscript(studentId);
        for (Map.Entry<Semester, List<Grade>> entry : transcript.entrySet()) {
            String semester = semesterName(entry.getKey());
            for (Grade g : entry.getValue()) {
                GradeResult r = ctx.grades.evaluate(g);
                if (r.complete()) {
                    withResults.add(entry.getKey());
                }
                Course c = courses.get(g.getCourseId());
                String courseName = c == null ? "#" + g.getCourseId() : (I18n.isKazakh() ? c.getNameKk() : c.getNameRu());
                lines.add(new Line(semester, courseName, text(g.getRk1()), text(g.getRk2()), text(g.getExam()),
                        text(r.total()), r.letter() == null ? "" : r.letter(), text(r.points())));
            }
        }
        table.setItems(FXCollections.observableArrayList(lines));
        table.setPlaceholder(new Label(I18n.get("mygrades.empty")));

        gpaLabel.setText(ctx.grades.gpaOf(studentId).toPlainString());
        semesterChips.getChildren().clear();
        for (Map.Entry<Semester, BigDecimal> e : ctx.grades.gpaBySemester(studentId).entrySet()) {
            // у текущего семестра экзаменов ещё нет: вместо «0.00» показываем прочерк
            String value = withResults.contains(e.getKey()) ? e.getValue().toPlainString() : I18n.get("common.none");
            Label chip = new Label(semesterName(e.getKey()) + ":  " + value);
            chip.getStyleClass().add("stat-chip");
            semesterChips.getChildren().add(chip);
        }
    }

    @FXML
    private void onExport() {
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName("my-grades.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File file = chooser.showSaveDialog(table.getScene().getWindow());
        if (file == null) {
            return;
        }
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{I18n.get("mygrades.col.semester"), I18n.get("mygrades.col.course"),
                I18n.get("gradebook.col.rk1"), I18n.get("gradebook.col.rk2"), I18n.get("gradebook.col.exam"),
                I18n.get("gradebook.col.total"), I18n.get("gradebook.col.letter"), I18n.get("mygrades.col.points")});
        for (Line line : table.getItems()) {
            rows.add(line.toArray());
        }
        try {
            CsvExporter.write(file.toPath(), rows);
            message(I18n.get("mygrades.exported") + ": " + file.getName(), false);
        } catch (Exception e) {
            message(Dialogs.messageOf(e), true);
        }
    }

    private static String semesterName(Semester s) {
        return I18n.format("semester.label", s.getNumber(), s.getAcademicYear());
    }

    private static String text(Object value) {
        if (value instanceof BigDecimal d) {
            return d.toPlainString();
        }
        return value == null ? "" : String.valueOf(value);
    }

    private static void bind(TableColumn<Line, String> column, Function<Line, String> getter) {
        column.setCellValueFactory(c -> new ReadOnlyStringWrapper(getter.apply(c.getValue())));
    }

    private void message(String text, boolean isError) {
        messageLabel.getStyleClass().setAll(isError ? "error-text" : "success-text");
        messageLabel.setText(text);
        messageLabel.setManaged(true);
        messageLabel.setVisible(true);
    }
}
