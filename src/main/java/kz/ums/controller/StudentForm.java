package kz.ums.controller;

import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import kz.ums.exception.DuplicateIinException;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.util.ArrayList;
import java.util.List;

/**
 * Форма «добавить / изменить студента». Поля с ошибкой подсвечиваются красным, а окно остаётся открытым,
 * пока данные не пройдут проверку модели и сервиса.
 */
final class StudentForm {

    /** Что сделать с готовым студентом (создать или обновить). Исключение сервиса показывается в форме. */
    interface Saver {
        void save(Student student) throws Exception;
    }

    private StudentForm() {
    }

    static boolean show(Student existing, List<StudentGroup> groups, Saver saver) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(I18n.get(existing == null ? "students.add" : "students.edit"));
        Dialogs.style(dialog);
        ButtonType saveType = new ButtonType(I18n.get("common.save"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType,
                new ButtonType(I18n.get("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE));

        TextField lastName = new TextField();
        TextField firstName = new TextField();
        TextField middleName = new TextField();
        TextField iin = new TextField();
        DatePicker birthDate = new DatePicker();
        TextField email = new TextField();
        TextField phone = new TextField();
        ComboBox<StudentGroup> group = new ComboBox<>();
        group.setMaxWidth(Double.MAX_VALUE);
        group.setItems(FXCollections.observableArrayList(groups));
        group.getItems().add(0, null);
        group.setCellFactory(list -> groupCell());
        group.setButtonCell(groupCell());
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        error.setManaged(false);
        error.setVisible(false);

        if (existing != null) {
            lastName.setText(existing.getLastName());
            firstName.setText(existing.getFirstName());
            middleName.setText(existing.getMiddleName());
            iin.setText(existing.getIin());
            birthDate.setValue(existing.getBirthDate());
            email.setText(existing.getEmail());
            phone.setText(existing.getPhone());
            for (StudentGroup g : groups) {
                if (g.getId().equals(existing.getGroupId())) {
                    group.setValue(g);
                }
            }
        }

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(8);
        grid.setPadding(new Insets(16, 8, 4, 8));
        grid.setPrefWidth(480);
        int row = 0;
        row = addRow(grid, row, "form.lastName", lastName);
        row = addRow(grid, row, "form.firstName", firstName);
        row = addRow(grid, row, "form.middleName", middleName);
        row = addRow(grid, row, "form.iin", iin);
        row = addRow(grid, row, "form.birthDate", birthDate);
        row = addRow(grid, row, "form.email", email);
        row = addRow(grid, row, "form.phone", phone);
        row = addRow(grid, row, "form.group", group);
        grid.add(error, 0, row, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Button ok = (Button) dialog.getDialogPane().lookupButton(saveType);
        ok.getStyleClass().add("primary-button");
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            for (Control c : List.of(lastName, firstName, middleName, iin, birthDate, email, phone)) {
                c.getStyleClass().remove("invalid");
            }
            Student candidate = new Student();
            if (existing != null) {
                candidate.setId(existing.getId());
                candidate.setStatus(existing.getStatus());
                candidate.setStatusReason(existing.getStatusReason());
                candidate.setEnrolledOn(existing.getEnrolledOn());
            }
            List<String> problems = new ArrayList<>();
            check(lastName, () -> candidate.setLastName(lastName.getText()), problems);
            check(firstName, () -> candidate.setFirstName(firstName.getText()), problems);
            check(middleName, () -> candidate.setMiddleName(middleName.getText()), problems);
            check(iin, () -> candidate.setIin(iin.getText()), problems);
            check(birthDate, () -> candidate.setBirthDate(birthDate.getValue()), problems);
            check(email, () -> candidate.setEmail(email.getText()), problems);
            candidate.setPhone(phone.getText());
            StudentGroup chosen = group.getValue();
            candidate.setGroupId(chosen == null ? null : chosen.getId());

            if (problems.isEmpty()) {
                try {
                    saver.save(candidate);
                    return;   // всё сохранено, окно закроется
                } catch (DuplicateIinException e) {
                    iin.getStyleClass().add("invalid");
                    problems.add(e.getMessage());
                } catch (Exception e) {
                    problems.add(Dialogs.messageOf(e));
                }
            }
            error.setText(String.join("\n", problems));
            error.setManaged(true);
            error.setVisible(true);
            event.consume();   // не закрываем окно
        });

        return dialog.showAndWait().filter(b -> b == saveType).isPresent();
    }

    private static ListCell<StudentGroup> groupCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(StudentGroup item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item == null ? I18n.get("common.none") : item.getCode());
            }
        };
    }

    private static void check(Control field, Runnable action, List<String> problems) {
        try {
            action.run();
        } catch (IllegalArgumentException e) {
            field.getStyleClass().add("invalid");
            problems.add(e.getMessage());
        }
    }

    private static int addRow(GridPane grid, int row, String labelKey, Control field) {
        Label label = new Label(I18n.get(labelKey));
        label.getStyleClass().add("field-label");
        grid.add(label, 0, row);
        grid.add(field, 1, row);
        GridPane.setHgrow(field, javafx.scene.layout.Priority.ALWAYS);
        return row + 1;
    }
}
