package kz.ums.controller;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.transform.Transform;
import kz.ums.AppContext;
import kz.ums.database.DatabaseManager;
import kz.ums.database.DemoDataLoader;
import kz.ums.model.Semester;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.ViewManager;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Скриншоты экранов второго участника для README и защиты. Запускается только вручную:
 * mvn test -Dtest=FriendScreenshotsTest -Dums.screenshots=docs/screenshots
 */
class FriendScreenshotsTest {

    @Test
    void saveScreenshots() throws Exception {
        String dir = System.getProperty("ums.screenshots");
        assumeTrue(dir != null, "скриншоты не запрошены");
        Path out = Path.of(dir);
        Files.createDirectories(out);
        assumeTrue(FxSupport.isAvailable(), "JavaFX недоступен (нет экрана)");

        DatabaseManager db = DatabaseManager.forUrl("jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        try (Connection keeper = db.getConnection()) {
            db.initSchema();
            AppContext.init(db);
            AppContext ctx = AppContext.get();
            new DemoDataLoader(db, ctx.hasher).load();
            I18n.setLanguage("ru");
            ctx.auth.login("admin", "admin12345");
            new DemoDataLoader(db, ctx.hasher).loadTimetable();   // те же аудитории и занятия, что видит Main

            Parent admin = shell();
            open(admin, "nav.courses");
            save(admin, out.resolve("10-admin-courses.png"));
            open(admin, "nav.groups");
            onFx(() -> {
                admin.applyCss();   // SplitPane показывает таблицу только после применения стилей
                ((TableView<?>) admin.lookup("#table")).getSelectionModel().selectLast();   // ИС-24: там демо-студенты
                return null;
            });
            save(admin, out.resolve("11-admin-groups.png"));
            open(admin, "nav.rooms");
            save(admin, out.resolve("12-admin-rooms.png"));
            open(admin, "nav.schedule");
            save(admin, out.resolve("13-admin-schedule.png"));
            open(admin, "nav.reports");
            onFx(() -> {
                ((Button) admin.lookup("#generateButton")).fire();
                return null;
            });
            save(admin, out.resolve("14-admin-report-rating.png"));
            onFx(() -> {
                @SuppressWarnings("unchecked")
                ComboBox<ReportsController.Kind> kind = (ComboBox<ReportsController.Kind>) admin.lookup("#kindBox");
                kind.setValue(ReportsController.Kind.COURSE_STATS);
                ((ComboBox<?>) admin.lookup("#courseBox")).getSelectionModel().selectFirst();
                @SuppressWarnings("unchecked")
                ComboBox<Semester> semester = (ComboBox<Semester>) admin.lookup("#semesterBox");
                semester.getSelectionModel().select(0);   // прошлый семестр: там есть экзамены
                ((Button) admin.lookup("#generateButton")).fire();
                return null;
            });
            save(admin, out.resolve("15-admin-report-course.png"));

            ctx.auth.login("student1", "student12345");
            Parent student = shell();
            open(student, "nav.schedule");
            save(student, out.resolve("16-student-schedule.png"));

            ctx.auth.login("teacher1", "teacher12345");
            Parent teacher = shell();
            open(teacher, "nav.schedule");
            save(teacher, out.resolve("18-teacher-schedule.png"));

            I18n.setLanguage("kk");
            ctx.auth.login("admin", "admin12345");
            Parent kk = shell();
            open(kk, "nav.schedule");
            save(kk, out.resolve("17-admin-schedule-kk.png"));
        } finally {
            SessionContext.getInstance().clear();
            I18n.setLanguage("ru");
        }
    }

    private static Parent shell() throws Exception {
        return onFx(() -> {
            Parent root = ViewManager.load("shell");
            Scene scene = new Scene(root, 1180, 720);
            scene.getStylesheets().add(ViewManager.stylesheet());
            return root;
        });
    }

    private static void open(Parent shell, String navKey) throws Exception {
        onFx(() -> {
            for (Node n : shell.lookupAll(".nav-button")) {
                if (n instanceof ToggleButton b && I18n.get(navKey).equals(b.getText())) {
                    b.fire();
                }
            }
            return null;
        });
    }

    private static void save(Parent root, Path file) throws Exception {
        WritableImage image = onFx(() -> {
            root.applyCss();
            root.layout();
            SnapshotParameters params = new SnapshotParameters();
            params.setTransform(Transform.scale(1.5, 1.5));
            return root.snapshot(params, null);
        });
        BufferedImage buffered = new BufferedImage((int) image.getWidth(), (int) image.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < buffered.getHeight(); y++) {
            for (int x = 0; x < buffered.getWidth(); x++) {
                buffered.setRGB(x, y, image.getPixelReader().getArgb(x, y));
            }
        }
        javax.imageio.ImageIO.write(buffered, "png", file.toFile());
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(work.call());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        return result.get(20, TimeUnit.SECONDS);
    }
}
