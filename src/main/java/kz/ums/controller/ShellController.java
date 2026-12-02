package kz.ums.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import kz.ums.AppContext;
import kz.ums.model.Permission;
import kz.ums.model.User;
import kz.ums.service.AccessPolicy;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.ViewManager;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Главное окно: меню слева зависит от роли, справа открывается выбранный раздел.
 * Разделы второго участника (courses, groups, rooms, schedule, reports) открываются по этим именам:
 * пока их файлов нет, ViewManager показывает заглушку.
 */
public class ShellController {

    private record Item(String name, BooleanSupplier visible) {
    }

    /** Раздел, открытый последним: после смены языка возвращаемся на него. */
    private static String lastPage;

    private static final List<Item> ITEMS = List.of(
            new Item("students", () -> AccessPolicy.can(Permission.VIEW_STUDENTS)),
            new Item("teachers", () -> AccessPolicy.can(Permission.MANAGE_TEACHERS)),
            new Item("gradebook", () -> AccessPolicy.can(Permission.EDIT_GRADES)),
            new Item("mygrades", () -> AccessPolicy.can(Permission.VIEW_OWN_GRADES)
                    && !AccessPolicy.can(Permission.EDIT_GRADES)),
            new Item("courses", () -> AccessPolicy.can(Permission.MANAGE_REFERENCE)),
            new Item("groups", () -> AccessPolicy.can(Permission.MANAGE_REFERENCE)),
            new Item("rooms", () -> AccessPolicy.can(Permission.MANAGE_REFERENCE)),
            new Item("schedule", () -> AccessPolicy.can(Permission.VIEW_SCHEDULE)),
            new Item("reports", () -> AccessPolicy.can(Permission.VIEW_REPORTS)));

    @FXML private VBox nav;
    @FXML private StackPane content;
    @FXML private Label userLabel;
    @FXML private Label roleLabel;
    @FXML private ToggleButton ruButton;
    @FXML private ToggleButton kkButton;

    @FXML
    private void initialize() {
        User user = SessionContext.getInstance().getCurrentUser();
        userLabel.setText(user.getLogin());
        roleLabel.setText(I18n.get("role." + user.getRole()));
        (I18n.isKazakh() ? kkButton : ruButton).setSelected(true);

        ToggleGroup group = new ToggleGroup();
        ToggleButton first = null;
        ToggleButton restore = null;
        for (Item item : ITEMS) {
            if (!item.visible().getAsBoolean()) {
                continue;
            }
            ToggleButton button = new ToggleButton(I18n.get("nav." + item.name()));
            button.getStyleClass().add("nav-button");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setToggleGroup(group);
            button.setOnAction(e -> open(item.name(), button));
            nav.getChildren().add(button);
            if (first == null) {
                first = button;
            }
            if (item.name().equals(lastPage)) {
                restore = button;
            }
        }
        // кнопка меню всегда остаётся нажатой: повторный клик не снимает выделение
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            }
        });
        ToggleButton start = restore != null ? restore : first;
        if (start != null) {
            start.fire();
        }
    }

    private void open(String name, ToggleButton button) {
        lastPage = name;
        button.setSelected(true);
        content.getChildren().setAll(ViewManager.load(name));
    }

    @FXML
    private void onRussian() {
        switchLanguage("ru");
    }

    @FXML
    private void onKazakh() {
        switchLanguage("kk");
    }

    private void switchLanguage(String tag) {
        I18n.setLanguage(tag);
        ViewManager.reload();
    }

    @FXML
    private void onLogout() {
        AppContext.get().auth.logout();
        lastPage = null;
        ViewManager.show("login");
    }
}
