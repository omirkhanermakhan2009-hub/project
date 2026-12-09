package kz.ums.controller;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import kz.ums.AppContext;
import kz.ums.model.Course;
import kz.ums.service.CourseService;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.util.List;

/**
 * Экран «Курсы»: таблица, поиск при вводе (по коду и названиям на обоих языках), сортировка,
 * добавить, изменить, удалить. Контроллер ничего не проверяет сам: ошибки приходят из модели
 * (IllegalArgumentException) и сервиса (DuplicateCodeException, EntityInUseException) и только показываются.
 */
public class CoursesController {

    @FXML private TableView<Course> table;
    @FXML private TableColumn<Course, String> codeColumn;
    @FXML private TableColumn<Course, String> nameRuColumn;
    @FXML private TableColumn<Course, String> nameKkColumn;
    @FXML private TableColumn<Course, String> creditsColumn;
    @FXML private TableColumn<Course, String> hoursColumn;
    @FXML private TableColumn<Course, String> departmentColumn;
    @FXML private TextField searchField;
    @FXML private ComboBox<CourseService.SortField> sortBox;
    @FXML private ToggleButton descToggle;
    @FXML private Button addButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Label countLabel;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();

    @FXML
    private void initialize() {
        table.setPlaceholder(new Label(I18n.get("common.empty")));
        codeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCode()));
        nameRuColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getNameRu()));
        nameKkColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getNameKk()));
        creditsColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getCredits())));
        hoursColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getLectureHours() + " / "
                + c.getValue().getPracticeHours() + " / " + c.getValue().getLabHours()));
        departmentColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getDepartment()));

        sortBox.setItems(FXCollections.observableArrayList(CourseService.SortField.values()));
        sortBox.setConverter(FormDialog.converter(f -> I18n.get("courses.sort." + f)));
        sortBox.setValue(CourseService.SortField.CODE);
        sortBox.setOnAction(e -> reload());
        searchField.textProperty().addListener((obs, old, now) -> reload());
        Screens.bindSelection(table, editButton, deleteButton);
        table.setRowFactory(tv -> {
            TableRow<Course> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    onEdit();
                }
            });
            return row;
        });
        onSortChanged();
    }

    @FXML
    private void onSortChanged() {
        descToggle.setText(I18n.get(descToggle.isSelected() ? "sort.desc" : "sort.asc"));
        reload();
    }

    @FXML
    private void onAdd() {
        if (showForm(null)) {
            reload();
        }
    }

    @FXML
    private void onEdit() {
        Course selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && showForm(selected)) {
            reload();
        }
    }

    @FXML
    private void onDelete() {
        Course selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || !Dialogs.confirm(I18n.format("courses.delete.confirm", selected.getCode()))) {
            return;
        }
        try {
            ctx.courses.delete(selected.getId());
            reload();
        } catch (Exception e) {
            // EntityInUseException: сервис уже написал, сколько групп, оценок и занятий ссылаются на курс
            Dialogs.error(Dialogs.messageOf(e));
        }
    }

    /** Форма курса. Каждое поле проверяет сеттер модели; повтор кода — DuplicateCodeException из сервиса. */
    private boolean showForm(Course existing) {
        FormDialog form = new FormDialog(existing == null ? "courses.add" : "courses.edit");
        TextField code = form.text("courses.col.code", existing == null ? "" : existing.getCode());
        TextField nameRu = form.text("courses.col.nameRu", existing == null ? "" : existing.getNameRu());
        TextField nameKk = form.text("courses.col.nameKk", existing == null ? "" : existing.getNameKk());
        TextField credits = form.text("courses.col.credits", existing == null ? "" : String.valueOf(existing.getCredits()));
        TextField lecture = form.text("courses.form.lecture", existing == null ? "0" : String.valueOf(existing.getLectureHours()));
        TextField practice = form.text("courses.form.practice", existing == null ? "0" : String.valueOf(existing.getPracticeHours()));
        TextField lab = form.text("courses.form.lab", existing == null ? "0" : String.valueOf(existing.getLabHours()));
        TextField department = form.text("courses.col.department", existing == null ? "" : existing.getDepartment());

        return form.show(f -> {
            // черновик с заведомо верными значениями; поля формы по очереди записываются сеттерами,
            // и каждый неверный ввод подсвечивает своё поле, а не только первое
            Course draft = new Course("NEW", "-", "-", Course.MIN_CREDITS, 0, 0, 0, "-");
            f.check(code, () -> draft.setCode(code.getText()));
            f.check(nameRu, () -> draft.setNameRu(nameRu.getText()));
            f.check(nameKk, () -> draft.setNameKk(nameKk.getText()));
            Integer c = f.number(credits);
            Integer l = f.number(lecture);
            Integer p = f.number(practice);
            Integer b = f.number(lab);
            if (c != null) {
                f.check(credits, () -> draft.setCredits(c));
            }
            if (l != null) {
                f.check(lecture, () -> draft.setLectureHours(l));
            }
            if (p != null) {
                f.check(practice, () -> draft.setPracticeHours(p));
            }
            if (b != null) {
                f.check(lab, () -> draft.setLabHours(b));
            }
            f.check(department, () -> draft.setDepartment(department.getText()));
            if (f.hasProblems()) {
                return;
            }
            try {
                if (existing == null) {
                    ctx.courses.create(draft);
                } else {
                    draft.setId(existing.getId());
                    ctx.courses.update(draft);
                }
            } catch (kz.ums.exception.DuplicateCodeException e) {
                f.mark(code, e.getMessage());
            }
        });
    }

    private void reload() {
        try {
            List<Course> found = ctx.courses.search(searchField.getText());
            List<Course> sorted = CourseService.sort(found, sortBox.getValue(), !descToggle.isSelected());
            table.setItems(FXCollections.observableArrayList(sorted));
            countLabel.setText(I18n.format("common.count", sorted.size()));
            Screens.hide(messageLabel);
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
    }
}
