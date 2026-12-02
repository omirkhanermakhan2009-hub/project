package kz.ums.controller;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.transform.Transform;
import kz.ums.AppContext;
import kz.ums.database.DatabaseManager;
import kz.ums.database.DemoDataLoader;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.ViewManager;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Не проверка, а инструмент: сохраняет скриншоты экранов на демо-данных для README и показа.
 * Запускается только явно:  mvn test -Dtest=ScreenshotsTest -Dums.screenshots=docs/screenshots
 */
class ScreenshotsTest {

    @Test
    void saveScreenshots() throws Exception {
        String dir = System.getProperty("ums.screenshots");
        assumeTrue(dir != null, "скриншоты не запрошены");
        Path out = Path.of(dir);
        Files.createDirectories(out);

        try {
            CountDownLatch started = new CountDownLatch(1);
            Platform.startup(started::countDown);
            started.await(10, TimeUnit.SECONDS);
        } catch (IllegalStateException alreadyStarted) {
            // JavaFX уже запущен другим тестом
        }

        DatabaseManager db = DatabaseManager.forUrl("jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        try (Connection keeper = db.getConnection()) {
            db.initSchema();
            AppContext.init(db);
            new DemoDataLoader(db, AppContext.get().hasher).load();
            I18n.setLanguage("ru");

            AppContext.get().auth.login("admin", "admin12345");
            Parent admin = shell();
            save(admin, out.resolve("02-admin-students.png"));
            openPage(admin, I18n.get("nav.teachers"));
            save(admin, out.resolve("03-admin-teachers.png"));
            openPage(admin, I18n.get("nav.schedule"));
            save(admin, out.resolve("06-placeholder-schedule.png"));

            AppContext.get().auth.login("teacher1", "teacher12345");
            Parent teacher = shell();
            openPage(teacher, I18n.get("nav.gradebook"));
            onFx(() -> {
                ComboBox<?> course = (ComboBox<?>) teacher.lookup("#courseBox");
                ComboBox<?> group = (ComboBox<?>) teacher.lookup("#groupBox");
                course.getSelectionModel().selectFirst();
                group.getSelectionModel().selectFirst();
                for (Node n : teacher.lookupAll(".secondary-button")) {
                    if (n instanceof Button b && I18n.get("gradebook.load").equals(b.getText())) {
                        b.fire();
                    }
                }
                return null;
            });
            Thread.sleep(1500);   // данные ведомости грузятся в фоне
            save(teacher, out.resolve("04-teacher-gradebook.png"));

            AppContext.get().auth.login("student1", "student12345");
            save(shell(), out.resolve("05-student-mygrades.png"));

            I18n.setLanguage("kk");
            AppContext.get().auth.login("admin", "admin12345");
            save(shell(), out.resolve("07-admin-students-kk.png"));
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

    private static void openPage(Parent shell, String title) throws Exception {
        onFx(() -> {
            for (Node n : shell.lookupAll(".nav-button")) {
                if (n instanceof ToggleButton b && title.equals(b.getText())) {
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
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        BufferedImage buffered = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader reader = image.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                buffered.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        ImageIO.write(buffered, "png", file.toFile());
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
