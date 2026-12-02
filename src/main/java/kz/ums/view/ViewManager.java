package kz.ums.view;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Переключает экраны: show("login") загружает /view/login.fxml в главное окно. */
public final class ViewManager {

    private static Stage stage;

    private ViewManager() {
    }

    public static void init(Stage primaryStage) {
        stage = primaryStage;
    }

    public static void show(String fxml) {
        if (stage == null) {
            throw new IllegalStateException("ViewManager.init(stage) не вызван");
        }
        try {
            Parent root = FXMLLoader.load(ViewManager.class.getResource("/view/" + fxml + ".fxml"));
            stage.setScene(new Scene(root));
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось загрузить экран " + fxml, e);
        }
    }
}
