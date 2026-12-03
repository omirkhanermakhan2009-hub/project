package kz.ums.controller;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;

/** Мелочи, общие для экранов справочников, расписания и отчётов. */
final class Screens {

    private Screens() {
    }

    /** Кнопки «Изменить» и «Удалить» доступны, только когда в таблице выбрана строка. */
    static void bindSelection(TableView<?> table, Button... buttons) {
        for (Button b : buttons) {
            b.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        }
    }

    /** Текст ошибки под таблицей. */
    static void show(Label label, String text) {
        label.setText(text);
        setShown(label, true);
    }

    static void hide(Label label) {
        setShown(label, false);
    }

    /** Показать или убрать элемент вместе с местом, которое он занимает. */
    static void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
}
