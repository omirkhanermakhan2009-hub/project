package kz.ums.view;

import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import kz.ums.util.I18n;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;

/** Переключает экраны: show("login") загружает /view/login.fxml в главное окно. */
public final class ViewManager {

    private static Stage stage;
    private static String currentName;

    private ViewManager() {
    }

    public static void init(Stage primaryStage) {
        stage = primaryStage;
    }

    /** Показывает экран на весь размер окна. */
    public static void show(String fxml) {
        if (stage == null) {
            throw new IllegalStateException("ViewManager.init(stage) не вызван");
        }
        currentName = fxml;
        Parent root = load(fxml);
        if (stage.getScene() == null) {
            Scene scene = new Scene(root, 1180, 720);
            scene.getStylesheets().add(stylesheet());
            stage.setScene(scene);
        } else {
            stage.getScene().setRoot(root);
        }
    }

    /** Перерисовывает текущий экран (нужно после смены языка). */
    public static void reload() {
        show(currentName);
    }

    /**
     * Загружает экран, не показывая его. Если файла экрана ещё нет (модуль другого человека),
     * возвращает заглушку с названием раздела, поэтому меню работает уже сейчас.
     */
    public static Parent load(String fxml) {
        URL url = ViewManager.class.getResource("/view/" + fxml + ".fxml");
        if (url == null) {
            return placeholder(fxml);
        }
        try {
            return FXMLLoader.load(url, I18n.bundle());
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось загрузить экран " + fxml, e);
        }
    }

    public static String stylesheet() {
        return ViewManager.class.getResource("/css/app.css").toExternalForm();
    }

    private static Parent placeholder(String name) {
        Label title = new Label(I18n.get("nav." + name));
        title.getStyleClass().add("page-title");
        Label note = new Label(I18n.get("nav.placeholder"));
        note.getStyleClass().add("muted");
        VBox box = new VBox(10, title, note);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("placeholder");
        return box;
    }
}
