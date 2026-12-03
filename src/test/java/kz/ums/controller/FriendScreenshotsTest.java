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
import kz.ums.model.Course;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.model.Semester;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.model.WeekParity;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.ViewManager;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.DayOfWeek;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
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
            AppContext ctx = AppContext.get();
            new DemoDataLoader(db, ctx.hasher).load();
            I18n.setLanguage("ru");
            ctx.auth.login("admin", "admin12345");
            seedSchedule(ctx);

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

    /** Несколько аудиторий и занятий у группы ИС-24, чтобы сетка не была пустой. */
    private static void seedSchedule(AppContext ctx) throws Exception {
        Room hall = ctx.rooms.create(new Room("101", "A", 120, RoomType.LECTURE, "проектор, микрофон"));
        Room computer = ctx.rooms.create(new Room("204", "B", 25, RoomType.COMPUTER, "25 ПК"));
        Room lab = ctx.rooms.create(new Room("310", "B", 30, RoomType.LAB, "стенды"));
        List<Course> courses = ctx.courses.findAll();
        List<Teacher> teachers = ctx.teachers.findAll();
        StudentGroup group = ctx.groups.findAll().get(0);
        Semester current = ctx.semesters.findCurrent().orElseThrow();
        Object[][] plan = {
                {LessonType.LECTURE, 0, 0, hall, DayOfWeek.MONDAY, 1, WeekParity.ALL},
                {LessonType.PRACTICE, 0, 0, computer, DayOfWeek.MONDAY, 2, WeekParity.ALL},
                {LessonType.LECTURE, 1, 1, hall, DayOfWeek.TUESDAY, 1, WeekParity.ALL},
                {LessonType.PRACTICE, 1, 1, computer, DayOfWeek.WEDNESDAY, 3, WeekParity.ODD},
                {LessonType.LAB, 0, 0, lab, DayOfWeek.THURSDAY, 2, WeekParity.EVEN},
                {LessonType.PRACTICE, 2, 2, computer, DayOfWeek.FRIDAY, 4, WeekParity.ALL}
        };
        for (Object[] p : plan) {
            ctx.schedule.place(Lesson.create((LessonType) p[0], courses.get((Integer) p[1]),
                    teachers.get((Integer) p[2]).getId(), group, (Room) p[3],
                    ctx.timeSlots.find((DayOfWeek) p[4], (Integer) p[5]).orElseThrow(), (WeekParity) p[6], current));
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
