package kz.ums.controller;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import kz.ums.AppContext;
import kz.ums.model.Permission;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.model.StudentStatus;
import kz.ums.service.AccessPolicy;
import kz.ums.service.ImportResult;
import kz.ums.service.SortField;
import kz.ums.util.I18n;
import kz.ums.view.Async;
import kz.ums.view.Dialogs;

import java.io.File;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Экран «Студенты»: таблица, поиск при вводе, сортировка, добавление, изменение, удаление. Всё через StudentService. */
public class StudentsController {

    @FXML private TableView<Student> table;
    @FXML private TableColumn<Student, String> nameColumn;
    @FXML private TableColumn<Student, String> iinColumn;
    @FXML private TableColumn<Student, String> groupColumn;
    @FXML private TableColumn<Student, String> statusColumn;
    @FXML private TableColumn<Student, String> gpaColumn;
    @FXML private TextField searchField;
    @FXML private ComboBox<SortField> sortBox;
    @FXML private ToggleButton descToggle;
    @FXML private Button addButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Button statusButton;
    @FXML private Button importButton;
    @FXML private Label countLabel;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();
    private final Map<Long, StudentGroup> groups = new HashMap<>();
    private final Map<Long, BigDecimal> gpa = new HashMap<>();

    @FXML
    private void initialize() {
        // кнопки изменения видны только тем, у кого есть право (у преподавателя — только просмотр)
        boolean canEdit = AccessPolicy.can(Permission.EDIT_STUDENTS);
        for (Button b : List.of(addButton, editButton, deleteButton, statusButton, importButton)) {
            b.setVisible(canEdit);
            b.setManaged(canEdit);
        }

        table.setPlaceholder(new Label(I18n.get("common.empty")));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(fullName(c.getValue())));
        iinColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getIin()));
        groupColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(groupCode(c.getValue())));
        statusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(I18n.get("status." + c.getValue().getStatus())));
        gpaColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                gpa.getOrDefault(c.getValue().getId(), BigDecimal.ZERO).toPlainString()));

        sortBox.setItems(FXCollections.observableArrayList(SortField.values()));
        sortBox.setConverter(new StringConverter<>() {
            @Override public String toString(SortField f) { return f == null ? "" : I18n.get("sort." + f); }
            @Override public SortField fromString(String s) { return null; }
        });
        sortBox.setValue(SortField.LAST_NAME);
        sortBox.setOnAction(e -> reload());
        updateDirectionText();

        searchField.textProperty().addListener((obs, old, now) -> reload());
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            boolean none = now == null;
            editButton.setDisable(none);
            deleteButton.setDisable(none);
            statusButton.setDisable(none);
        });
        editButton.setDisable(true);
        deleteButton.setDisable(true);
        statusButton.setDisable(true);
        table.setRowFactory(tv -> {
            var row = new javafx.scene.control.TableRow<Student>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty() && canEdit) {
                    onEdit();
                }
            });
            return row;
        });

        try {
            for (StudentGroup g : ctx.groups.findAll()) {
                groups.put(g.getId(), g);
            }
        } catch (RuntimeException e) {
            showMessage(Dialogs.messageOf(e));
        }
        reload();
    }

    @FXML
    private void onSortChanged() {
        updateDirectionText();
        reload();
    }

    @FXML
    private void onAdd() {
        List<StudentGroup> list = List.copyOf(groups.values());
        if (StudentForm.show(null, list, ctx.students::create)) {
            reload();
        }
    }

    @FXML
    private void onEdit() {
        Student selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && StudentForm.show(selected, List.copyOf(groups.values()), ctx.students::update)) {
            reload();
        }
    }

    @FXML
    private void onDelete() {
        Student selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || !Dialogs.confirm(I18n.format("students.delete.confirm", fullName(selected)))) {
            return;
        }
        try {
            ctx.students.delete(selected.getId());
            reload();
        } catch (RuntimeException e) {
            Dialogs.error(Dialogs.messageOf(e));
        }
    }

    /** Смена статуса: при отчислении сервис требует причину и покажет понятное сообщение. */
    @FXML
    private void onStatus() {
        Student selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(I18n.get("students.status.title"));
        Dialogs.style(dialog);
        ButtonType saveType = new ButtonType(I18n.get("common.save"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType,
                new ButtonType(I18n.get("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE));

        ChoiceBox<StudentStatus> status = new ChoiceBox<>(FXCollections.observableArrayList(StudentStatus.values()));
        status.setConverter(new StringConverter<>() {
            @Override public String toString(StudentStatus s) { return s == null ? "" : I18n.get("status." + s); }
            @Override public StudentStatus fromString(String s) { return null; }
        });
        status.setValue(selected.getStatus());
        TextField reason = new TextField(selected.getStatusReason());
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        VBox box = new VBox(8, label("form.status"), status, label("form.reason"), reason, error);
        box.setPrefWidth(380);
        dialog.getDialogPane().setContent(box);

        Button ok = (Button) dialog.getDialogPane().lookupButton(saveType);
        ok.getStyleClass().add("primary-button");
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            try {
                ctx.students.changeStatus(selected.getId(), status.getValue(), reason.getText());
            } catch (Exception e) {
                error.setText(Dialogs.messageOf(e));
                event.consume();
            }
        });
        if (dialog.showAndWait().filter(b -> b == saveType).isPresent()) {
            reload();
        }
    }

    @FXML
    private void onImport() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.get("students.import.title"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File file = chooser.showOpenDialog(table.getScene().getWindow());
        if (file == null) {
            return;
        }
        importButton.setDisable(true);
        Async.run(() -> ctx.students.importFromCsv(file.toPath()),
                result -> {
                    importButton.setDisable(false);
                    showImportResult(result);
                    reload();
                },
                error -> {
                    importButton.setDisable(false);
                    Dialogs.error(Dialogs.messageOf(error));
                });
    }

    private void showImportResult(ImportResult result) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION,
                I18n.format("students.import.result", result.imported(), result.errors().size()), ButtonType.OK);
        alert.setTitle(I18n.get("students.import.title"));
        alert.setHeaderText(null);
        if (!result.errors().isEmpty()) {
            TextArea details = new TextArea(String.join("\n", result.errors()));
            details.setEditable(false);
            details.setPrefRowCount(8);
            alert.getDialogPane().setExpandableContent(details);
            alert.getDialogPane().setExpanded(true);
        }
        Dialogs.style(alert);
        alert.showAndWait();
    }

    private void reload() {
        try {
            List<Student> found = ctx.students.search(searchField.getText());
            gpa.clear();
            for (Student s : found) {
                gpa.put(s.getId(), ctx.grades.gpaOf(s.getId()));
            }
            List<Student> sorted = ctx.students.sortBy(found, sortBox.getValue(), !descToggle.isSelected());
            table.setItems(FXCollections.observableArrayList(sorted));
            countLabel.setText(I18n.format("common.count", sorted.size()));
            hideMessage();
        } catch (RuntimeException e) {
            showMessage(Dialogs.messageOf(e));
        }
    }

    private void updateDirectionText() {
        descToggle.setText(I18n.get(descToggle.isSelected() ? "sort.desc" : "sort.asc"));
    }

    private static Label label(String key) {
        Label l = new Label(I18n.get(key));
        l.getStyleClass().add("field-label");
        return l;
    }

    private String groupCode(Student s) {
        StudentGroup g = s.getGroupId() == null ? null : groups.get(s.getGroupId());
        return g == null ? I18n.get("common.none") : g.getCode();
    }

    private static String fullName(Student s) {
        return (s.getLastName() + " " + s.getFirstName()
                + (s.getMiddleName() == null ? "" : " " + s.getMiddleName())).trim();
    }

    private void showMessage(String text) {
        messageLabel.setText(text);
        messageLabel.setManaged(true);
        messageLabel.setVisible(true);
    }

    private void hideMessage() {
        messageLabel.setManaged(false);
        messageLabel.setVisible(false);
    }
}
