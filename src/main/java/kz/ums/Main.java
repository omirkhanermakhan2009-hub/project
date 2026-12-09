package kz.ums;

import javafx.application.Application;
import javafx.stage.Stage;
import kz.ums.database.DatabaseManager;
import kz.ums.database.DemoDataLoader;
import kz.ums.exception.UmsException;
import kz.ums.view.ViewManager;

/** Точка входа. Только запуск: никакой логики здесь нет. */
public class Main extends Application {

    @Override
    public void start(Stage stage) throws UmsException {
        DatabaseManager db = DatabaseManager.fromConfig();
        db.initSchema();
        AppContext.init(db);
        DemoDataLoader demo = new DemoDataLoader(db, AppContext.get().hasher);
        demo.load();
        demo.loadTimetable();   // демо-аудитории и занятия, чтобы расписание не было пустым

        ViewManager.init(stage);
        stage.setTitle("UMS");
        stage.setMinWidth(1000);
        stage.setMinHeight(640);
        ViewManager.show("login");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
