package kz.ums.controller;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import kz.ums.AppContext;
import kz.ums.model.Course;
import kz.ums.model.Role;
import kz.ums.model.Semester;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.report.Report;
import kz.ums.report.ReportResult;
import kz.ums.service.ReportService;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Экран «Отчёты»: выбор отчёта и параметров, таблица результата (колонки строятся из headers()),
 * график BarChart для рейтинга и статистики курса, выгрузка в CSV и TXT. Сами отчёты и права —
 * в ReportService; экран не считает ни одного числа.
 */
public class ReportsController {

    /** Какой отчёт и какие параметры ему нужны. */
    enum Kind {
        GRADE_SHEET(true, true, true, false, false),
        GPA_RATING(false, true, false, false, false),
        RISK_GROUP(false, true, false, false, true),
        COURSE_STATS(true, false, true, false, false),
        TEACHER_LOAD(true, false, false, true, false);

        final boolean semester;
        final boolean group;
        final boolean course;
        final boolean teacher;
        final boolean threshold;

        Kind(boolean semester, boolean group, boolean course, boolean teacher, boolean threshold) {
            this.semester = semester;
            this.group = group;
            this.course = course;
            this.teacher = teacher;
            this.threshold = threshold;
        }
    }

    @FXML private ComboBox<Kind> kindBox;
    @FXML private ComboBox<Semester> semesterBox;
    @FXML private ComboBox<StudentGroup> groupBox;
    @FXML private ComboBox<Course> courseBox;
    @FXML private ComboBox<Teacher> teacherBox;
    @FXML private TextField thresholdField;
    @FXML private Button generateButton;
    @FXML private Button csvButton;
    @FXML private Button txtButton;
    @FXML private Label titleLabel;
    @FXML private TableView<List<String>> table;
    @FXML private BarChart<String, Number> chart;
    @FXML private Label footerLabel;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();
    private Report report;

    @FXML
    private void initialize() {
        table.setPlaceholder(new Label(I18n.get("reports.choose")));
        kindBox.setItems(FXCollections.observableArrayList(Kind.values()));
        kindBox.setConverter(FormDialog.converter(k -> I18n.get("reports.kind." + k)));
        kindBox.setOnAction(e -> showParameters());
        try {
            semesterBox.setItems(FXCollections.observableArrayList(ctx.semesters.findAll()));
            semesterBox.setConverter(FormDialog.converter(Semester::toString));
            semesterBox.setValue(ctx.semesters.findCurrent().orElse(null));

            // null в списке групп — «все группы» (для рейтинга и группы риска)
            List<StudentGroup> groups = new ArrayList<>();
            groups.add(null);
            groups.addAll(ctx.groups.findAll());
            groupBox.setItems(FXCollections.observableArrayList(groups));
            groupBox.setConverter(FormDialog.converter(StudentGroup::getCode));
            groupBox.setButtonCell(FormDialog.cell(StudentGroup::getCode, I18n.get("reports.allGroups")));
            groupBox.setCellFactory(l -> FormDialog.cell(StudentGroup::getCode, I18n.get("reports.allGroups")));
            groupBox.setPromptText(I18n.get("reports.allGroups"));

            courseBox.setItems(FXCollections.observableArrayList(ctx.courses.findAll()));
            courseBox.setConverter(FormDialog.converter(Course::toString));
            courseBox.setPromptText(I18n.get("schedule.form.course"));

            // преподаватель выбирает только себя, админ — любого
            List<Teacher> teachers = new ArrayList<>(ctx.teachers.findAll());
            Long me = SessionContext.getInstance().getCurrentUser().getPersonId();
            if (SessionContext.getInstance().getRole() == Role.TEACHER) {
                teachers.removeIf(t -> !t.getId().equals(me));
            }
            teacherBox.setItems(FXCollections.observableArrayList(teachers));
            teacherBox.setConverter(FormDialog.converter(Teacher::getShortName));
            teacherBox.setPromptText(I18n.get("schedule.form.teacher"));
            if (teachers.size() == 1) {
                teacherBox.setValue(teachers.get(0));
            }
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
        kindBox.setValue(Kind.GPA_RATING);
        showParameters();
        setExportEnabled(false);
        Screens.setShown(chart, false);
    }

    /** Показывает только те параметры, которые нужны выбранному отчёту. */
    private void showParameters() {
        Kind kind = kindBox.getValue();
        Screens.setShown(semesterBox, kind != null && kind.semester);
        Screens.setShown(groupBox, kind != null && kind.group);
        Screens.setShown(courseBox, kind != null && kind.course);
        Screens.setShown(teacherBox, kind != null && kind.teacher);
        Screens.setShown(thresholdField, kind != null && kind.threshold);
    }

    @FXML
    private void onGenerate() {
        Screens.hide(messageLabel);
        clearResult();   // старый отчёт не должен остаться на экране и уйти в файл под новым именем
        try {
            report = build(kindBox.getValue());
            if (report != null) {
                show(report);
            }
        } catch (RuntimeException e) {
            // AccessDeniedException (не свой курс), IllegalArgumentException (неверный порог) и т. п.
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
    }

    /** Собирает отчёт через ReportService. null — не выбран обязательный параметр (сообщение уже показано). */
    private Report build(Kind kind) {
        Semester semester = semesterBox.getValue();
        StudentGroup group = groupBox.getValue();
        Course course = courseBox.getValue();
        Teacher teacher = teacherBox.getValue();
        List<String> missing = new ArrayList<>();
        if (kind.semester && semester == null) {
            missing.add(I18n.get("reports.param.semester"));
        }
        if (kind == Kind.GRADE_SHEET && group == null) {
            missing.add(I18n.get("reports.param.group"));
        }
        if (kind.course && course == null) {
            missing.add(I18n.get("reports.param.course"));
        }
        if (kind.teacher && teacher == null) {
            missing.add(I18n.get("reports.param.teacher"));
        }
        if (!missing.isEmpty()) {
            Screens.show(messageLabel, I18n.format("reports.missing", String.join(", ", missing)));
            return null;
        }
        return switch (kind) {
            case GRADE_SHEET -> ctx.reports.groupGradeSheet(group.getId(), course.getId(), semester.getId());
            case GPA_RATING -> ctx.reports.gpaRating(group == null ? null : group.getId());
            case RISK_GROUP -> ctx.reports.riskGroup(group == null ? null : group.getId(), threshold());
            case COURSE_STATS -> ctx.reports.courseStats(course.getId(), semester.getId());
            case TEACHER_LOAD -> ctx.reports.teacherLoad(teacher.getId(), semester.getId());
        };
    }

    /** Порог GPA из поля; пусто — порог по умолчанию (null). */
    private BigDecimal threshold() {
        String text = thresholdField.getText().trim().replace(',', '.');
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(I18n.format("err.form.number", I18n.get("reports.threshold")));
        }
    }

    /** Таблица из headers() и rows(): колонки создаются здесь, потому что у каждого отчёта они свои. */
    private void show(Report report) {
        ReportResult result = report.getResult();
        titleLabel.setText(result.title());
        table.getColumns().clear();
        for (int i = 0; i < result.headers().size(); i++) {
            int index = i;
            TableColumn<List<String>, String> column = new TableColumn<>(result.headers().get(i));
            column.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().get(index)));
            // клик по заголовку сортирует: числа как числа, текст по алфавиту (правило из ReportService)
            column.setComparator(ReportService::compareCells);
            column.setMinWidth(Math.max(80, result.headers().get(i).length() * 9 + 24));
            table.getColumns().add(column);
        }
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setItems(FXCollections.observableArrayList(result.rows()));
        table.setPlaceholder(new Label(I18n.get("common.empty")));
        footerLabel.setText(String.join("   ", result.footer()));

        Map<String, Number> data = report.chartData();
        chart.getData().clear();
        if (!data.isEmpty()) {
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            data.forEach((label, value) -> series.getData().add(new XYChart.Data<>(label, value)));
            chart.getData().add(series);
        }
        Screens.setShown(chart, !data.isEmpty());
        setExportEnabled(true);
    }

    @FXML
    private void onExportCsv() {
        export("csv");
    }

    @FXML
    private void onExportTxt() {
        export("txt");
    }

    private void export(String extension) {
        if (report == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.get(extension.equals("csv") ? "reports.exportCsv" : "reports.exportTxt"));
        chooser.setInitialFileName(I18n.get("reports.kind." + kindBox.getValue()) + "." + extension);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(extension.toUpperCase(), "*." + extension));
        File file = chooser.showSaveDialog(table.getScene().getWindow());
        if (file == null) {
            return;
        }
        try {
            if (extension.equals("csv")) {
                report.exportCsv(file.toPath());
            } else {
                report.exportTxt(file.toPath());
            }
            Dialogs.info(I18n.format("reports.saved", file.getAbsolutePath()));
        } catch (Exception e) {
            Dialogs.error(Dialogs.messageOf(e));   // ReportExportException: нет папки, нет прав, файл открыт
        }
    }

    /** Убирает прошлый результат: таблицу, график, подвал и кнопки выгрузки. */
    private void clearResult() {
        report = null;
        titleLabel.setText("");
        table.getColumns().clear();
        table.getItems().clear();
        table.setPlaceholder(new Label(I18n.get("reports.choose")));
        footerLabel.setText("");
        chart.getData().clear();
        Screens.setShown(chart, false);
        setExportEnabled(false);
    }

    private void setExportEnabled(boolean enabled) {
        csvButton.setDisable(!enabled);
        txtButton.setDisable(!enabled);
    }
}
