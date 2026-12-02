package kz.ums;

import javafx.application.Application;
import javafx.stage.Stage;
import kz.ums.database.DatabaseManager;
import kz.ums.view.ViewManager;

/** Точка входа. Только запуск: никакой логики здесь нет. */
public class Main extends Application {

    @Override
    public void start(Stage stage) {
        // Создаём таблицы при старте (файлов схемы ещё может не быть — тогда они пропускаются)
        DatabaseManager.fromConfig().initSchema();

        ViewManager.init(stage);
        stage.setTitle("UMS");
        ViewManager.show("main");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
