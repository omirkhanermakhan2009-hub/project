package kz.ums;

import javafx.application.Application;
import javafx.stage.Stage;
import kz.ums.database.DatabaseManager;
import kz.ums.database.DemoDataLoader;
import kz.ums.exception.UmsException;
import kz.ums.util.Pbkdf2PasswordHasher;
import kz.ums.view.ViewManager;

/** Точка входа. Только запуск: никакой логики здесь нет. */
public class Main extends Application {

    @Override
    public void start(Stage stage) throws UmsException {
        // Создаём таблицы при старте (файлов схемы ещё может не быть — тогда они пропускаются)
        DatabaseManager db = DatabaseManager.fromConfig();
        db.initSchema();
        new DemoDataLoader(db, new Pbkdf2PasswordHasher()).load();

        ViewManager.init(stage);
        stage.setTitle("UMS");
        ViewManager.show("main");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
