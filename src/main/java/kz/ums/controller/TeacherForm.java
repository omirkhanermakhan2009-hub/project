package kz.ums.controller;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import kz.ums.exception.DuplicateIinException;
import kz.ums.model.Teacher;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.util.ArrayList;
import java.util.List;

/** Форма «добавить / изменить преподавателя» (устроена так же, как StudentForm). */
final class TeacherForm {

    interface Saver {
        void save(Teacher teacher) throws Exception;
    }

    private TeacherForm() {
    }

    static boolean show(Teacher existing, Saver saver) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(I18n.get(existing == null ? "teachers.add" : "teachers.edit"));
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
        TextField department = new TextField();
        TextField position = new TextField();
        TextField degree = new TextField();
        TextField hours = new TextField("0");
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
            department.setText(existing.getDepartment());
            position.setText(existing.getPosition());
            degree.setText(existing.getDegree());
            hours.setText(String.valueOf(existing.getWeeklyHours()));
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
        row = addRow(grid, row, "form.department", department);
        row = addRow(grid, row, "form.position", position);
        row = addRow(grid, row, "form.degree", degree);
        row = addRow(grid, row, "form.weeklyHours", hours);
        grid.add(error, 0, row, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Button ok = (Button) dialog.getDialogPane().lookupButton(saveType);
        ok.getStyleClass().add("primary-button");
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            for (Control c : List.of(lastName, firstName, middleName, iin, birthDate, email, phone, department, hours)) {
                c.getStyleClass().remove("invalid");
            }
            Teacher candidate = new Teacher();
            if (existing != null) {
                candidate.setId(existing.getId());
            }
            List<String> problems = new ArrayList<>();
            check(lastName, () -> candidate.setLastName(lastName.getText()), problems);
            check(firstName, () -> candidate.setFirstName(firstName.getText()), problems);
            check(middleName, () -> candidate.setMiddleName(middleName.getText()), problems);
            check(iin, () -> candidate.setIin(iin.getText()), problems);
            check(birthDate, () -> candidate.setBirthDate(birthDate.getValue()), problems);
            check(email, () -> candidate.setEmail(email.getText()), problems);
            check(hours, () -> candidate.setWeeklyHours(Integer.parseInt(hours.getText().trim())), problems);
            candidate.setPhone(phone.getText());
            candidate.setDepartment(department.getText());
            candidate.setPosition(position.getText());
            candidate.setDegree(degree.getText());

            if (problems.isEmpty()) {
                try {
                    saver.save(candidate);
                    return;
                } catch (DuplicateIinException e) {
                    iin.getStyleClass().add("invalid");
                    problems.add(e.getMessage());
                } catch (Exception e) {
                    if (department.getText().isBlank()) {
                        department.getStyleClass().add("invalid");
                    }
                    problems.add(Dialogs.messageOf(e));
                }
            }
            error.setText(String.join("\n", problems));
            error.setManaged(true);
            error.setVisible(true);
            event.consume();
        });

        return dialog.showAndWait().filter(b -> b == saveType).isPresent();
    }

    private static void check(Control field, Runnable action, List<String> problems) {
        try {
            action.run();
        } catch (NumberFormatException e) {
            field.getStyleClass().add("invalid");
            problems.add(I18n.get("form.weeklyHours") + ": " + e.getMessage());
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
        GridPane.setHgrow(field, Priority.ALWAYS);
        return row + 1;
    }
}
