package kz.ums.view;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import kz.ums.exception.AccessDeniedException;
import kz.ums.util.I18n;

/** Стандартные окна сообщений. Тексты берутся из properties, ошибки сервисов показываются понятным текстом. */
public final class Dialogs {

    private Dialogs() {
    }

    public static void error(String message) {
        show(Alert.AlertType.ERROR, I18n.get("common.error"), message);
    }

    public static void info(String message) {
        show(Alert.AlertType.INFORMATION, I18n.get("common.info"), message);
    }

    public static boolean confirm(String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message,
                new ButtonType(I18n.get("common.yes"), javafx.scene.control.ButtonBar.ButtonData.YES),
                new ButtonType(I18n.get("common.no"), javafx.scene.control.ButtonBar.ButtonData.NO));
        alert.setTitle(I18n.get("common.confirm"));
        alert.setHeaderText(null);
        style(alert);
        return alert.showAndWait()
                .filter(b -> b.getButtonData() == javafx.scene.control.ButtonBar.ButtonData.YES)
                .isPresent();
    }

    /** Текст ошибки для пользователя: у наших исключений сообщение уже написано по-человечески. */
    public static String messageOf(Throwable t) {
        if (t instanceof AccessDeniedException) {
            return I18n.get("err.access") + " (" + t.getMessage() + ")";
        }
        if (t.getMessage() != null && !t.getMessage().isBlank()) {
            return t.getMessage();
        }
        return t.getClass().getSimpleName();
    }

    public static void style(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(ViewManager.stylesheet());
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        style(alert);
        alert.showAndWait();
    }
}
