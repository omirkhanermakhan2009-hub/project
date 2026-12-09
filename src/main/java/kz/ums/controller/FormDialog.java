package kz.ums.controller;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.util.StringConverter;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Общий диалог-форма для экранов справочников и расписания: поля в два столбца,
 * красная подсветка неверного поля и текст ошибки под формой. Окно не закрывается,
 * пока сохранение не прошло. Сами проверки делают модель и сервис, форма их только показывает.
 */
final class FormDialog {

    /** Что сделать по кнопке «Сохранить». Бросает исключение — форма покажет его текст и останется открытой. */
    interface Action {
        void run(FormDialog form) throws Exception;
    }

    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final ButtonType saveType = new ButtonType(I18n.get("common.save"), ButtonBar.ButtonData.OK_DONE);
    private final GridPane grid = new GridPane();
    private final Label error = new Label();
    private final List<Control> fields = new ArrayList<>();
    private final Map<Control, String> labels = new HashMap<>();
    private final List<String> problems = new ArrayList<>();
    private int row;

    FormDialog(String titleKey) {
        dialog.setTitle(I18n.get(titleKey));
        Dialogs.style(dialog);
        dialog.getDialogPane().getButtonTypes().addAll(saveType,
                new ButtonType(I18n.get("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE));
        grid.setHgap(12);
        grid.setVgap(8);
        grid.setPadding(new Insets(16, 8, 4, 8));
        grid.setPrefWidth(480);
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        error.setMaxWidth(460);
        dialog.getDialogPane().setContent(grid);
    }

    /** Добавляет строку «подпись — поле». */
    <T extends Control> T field(String labelKey, T control) {
        Label label = new Label(I18n.get(labelKey));
        label.getStyleClass().add("field-label");
        grid.add(label, 0, row);
        grid.add(control, 1, row);
        GridPane.setHgrow(control, Priority.ALWAYS);
        control.setMaxWidth(Double.MAX_VALUE);
        fields.add(control);
        labels.put(control, label.getText());
        row++;
        return control;
    }

    TextField text(String labelKey, String value) {
        return field(labelKey, new TextField(value == null ? "" : value));
    }

    /** Выпадающий список; label — как показывать элемент (null показывается как «—»). */
    <T> ComboBox<T> combo(String labelKey, List<T> items, Function<T, String> label, T selected) {
        ComboBox<T> box = new ComboBox<>();
        box.getItems().setAll(items);
        box.setConverter(converter(label));
        box.setCellFactory(list -> cell(label));
        box.setButtonCell(cell(label));
        box.setValue(selected);
        return field(labelKey, box);
    }

    // ---------- проверки при сохранении ----------

    /** Выполняет сеттер модели; IllegalArgumentException подсвечивает поле и запоминает текст. */
    void check(Control field, Runnable setter) {
        try {
            setter.run();
        } catch (IllegalArgumentException e) {
            mark(field, e.getMessage());
        }
    }

    /** Целое число из поля; не число — поле красное и null. */
    Integer number(TextField field) {
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            mark(field, I18n.format("err.form.number", labelOf(field)));
            return null;
        }
    }

    /** Значение выпадающего списка; не выбрано — поле красное и null. */
    <T> T required(ComboBox<T> box) {
        if (box.getValue() == null) {
            mark(box, I18n.format("err.form.choose", labelOf(box)));
        }
        return box.getValue();
    }

    void mark(Control field, String message) {
        if (field != null && !field.getStyleClass().contains("invalid")) {
            field.getStyleClass().add("invalid");
        }
        problems.add(message);
    }

    boolean hasProblems() {
        return !problems.isEmpty();
    }

    /** Показывает окно. true — сохранено (Action прошёл без ошибок). */
    boolean show(Action action) {
        grid.add(error, 0, row, 2, 1);
        error.setManaged(false);
        error.setVisible(false);
        Button ok = (Button) dialog.getDialogPane().lookupButton(saveType);
        ok.getStyleClass().add("primary-button");
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            problems.clear();
            for (Control c : fields) {
                c.getStyleClass().remove("invalid");
            }
            try {
                action.run(this);
                if (!hasProblems()) {
                    return;   // всё сохранено — окно закроется
                }
            } catch (Exception e) {
                problems.add(Dialogs.messageOf(e));
            }
            error.setText(String.join("\n", problems));
            error.setManaged(true);
            error.setVisible(true);
            event.consume();   // окно остаётся открытым
        });
        return dialog.showAndWait().filter(b -> b == saveType).isPresent();
    }

    // ---------- мелочи ----------

    private String labelOf(Control field) {
        return labels.getOrDefault(field, "");
    }

    static <T> StringConverter<T> converter(Function<T, String> label) {
        return new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? I18n.get("common.none") : label.apply(item);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    static <T> ListCell<T> cell(Function<T, String> label) {
        return cell(label, I18n.get("common.none"));
    }

    /** Ячейка списка; noneText — подпись для пустого выбора null, например «Все типы». */
    static <T> ListCell<T> cell(Function<T, String> label, String noneText) {
        return new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item == null ? noneText : label.apply(item));
            }
        };
    }
}
