package kz.ums.controller;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import kz.ums.AppContext;
import kz.ums.model.Teacher;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.util.List;

/** Экран «Преподаватели» (только для администратора): таблица, поиск, CRUD. */
public class TeachersController {

    @FXML private TableView<Teacher> table;
    @FXML private TableColumn<Teacher, String> nameColumn;
    @FXML private TableColumn<Teacher, String> iinColumn;
    @FXML private TableColumn<Teacher, String> departmentColumn;
    @FXML private TableColumn<Teacher, String> positionColumn;
    @FXML private TableColumn<Teacher, String> hoursColumn;
    @FXML private TextField searchField;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Label countLabel;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();

    @FXML
    private void initialize() {
        table.setPlaceholder(new Label(I18n.get("common.empty")));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(fullName(c.getValue())));
        iinColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getIin()));
        departmentColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(nullToDash(c.getValue().getDepartment())));
        positionColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(nullToDash(c.getValue().getPosition())));
        hoursColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getWeeklyHours())));

        searchField.textProperty().addListener((obs, old, now) -> reload());
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            editButton.setDisable(now == null);
            deleteButton.setDisable(now == null);
        });
        editButton.setDisable(true);
        deleteButton.setDisable(true);
        reload();
    }

    @FXML
    private void onAdd() {
        if (TeacherForm.show(null, ctx.teachers::create)) {
            reload();
        }
    }

    @FXML
    private void onEdit() {
        Teacher selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && TeacherForm.show(selected, ctx.teachers::update)) {
            reload();
        }
    }

    @FXML
    private void onDelete() {
        Teacher selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || !Dialogs.confirm(I18n.format("teachers.delete.confirm", fullName(selected)))) {
            return;
        }
        try {
            ctx.teachers.delete(selected.getId());
            reload();
        } catch (RuntimeException e) {
            Dialogs.error(Dialogs.messageOf(e));
        }
    }

    private void reload() {
        try {
            List<Teacher> found = ctx.teachers.search(searchField.getText());
            table.setItems(FXCollections.observableArrayList(found));
            countLabel.setText(I18n.format("common.count", found.size()));
            messageLabel.setManaged(false);
            messageLabel.setVisible(false);
        } catch (RuntimeException e) {
            messageLabel.setText(Dialogs.messageOf(e));
            messageLabel.setManaged(true);
            messageLabel.setVisible(true);
        }
    }

    private static String fullName(Teacher t) {
        return (t.getLastName() + " " + t.getFirstName()
                + (t.getMiddleName() == null ? "" : " " + t.getMiddleName())).trim();
    }

    private static String nullToDash(String s) {
        return s == null || s.isBlank() ? I18n.get("common.none") : s;
    }
}
