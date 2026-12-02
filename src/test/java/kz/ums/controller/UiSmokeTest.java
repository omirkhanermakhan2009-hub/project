package kz.ums.controller;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import kz.ums.AppContext;
import kz.ums.database.DemoDataLoader;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.ViewManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Проверяет, что каждый экран загружается для своей роли: FXML читается, контроллер находит все поля,
 * а initialize() получает данные из сервисов без ошибок. Без экрана (например, на сервере CI) тест пропускается.
 */
class UiSmokeTest {

    private static boolean fxAvailable;

    private RepositoryTestSupport support;

    @BeforeAll
    static void startFx() {
        try {
            CountDownLatch started = new CountDownLatch(1);
            Platform.startup(started::countDown);
            fxAvailable = started.await(10, TimeUnit.SECONDS);
        } catch (IllegalStateException alreadyStarted) {
            fxAvailable = true;
        } catch (Throwable noDisplay) {
            fxAvailable = false;
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        assumeTrue(fxAvailable, "JavaFX недоступен (нет экрана)");
        support = new RepositoryTestSupport();
        AppContext.init(support.db);
        new DemoDataLoader(support.db, AppContext.get().hasher).load();
        I18n.setLanguage("ru");
    }

    @AfterEach
    void tearDown() throws Exception {
        SessionContext.getInstance().clear();
        I18n.setLanguage("ru");   // язык общий для всех тестов: возвращаем русский
        if (support != null) {
            support.close();
        }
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
        try {
            return result.get(20, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            throw new AssertionError("Экран не загрузился: " + e.getCause(), e.getCause());
        }
    }

    @SuppressWarnings("unchecked")
    private static TableView<Object> table(Parent root) {
        return (TableView<Object>) root.lookup(".table-view");
    }

    @Test
    void loginScreenLoadsInBothLanguages() throws Exception {
        assertNotNull(onFx(() -> ViewManager.load("login")));
        I18n.setLanguage("kk");
        assertNotNull(onFx(() -> ViewManager.load("login")));
    }

    @Test
    void adminSeesStudentsAndTeachersWithData() throws Exception {
        AppContext.get().auth.login("admin", "admin12345");
        assertNotNull(onFx(() -> ViewManager.load("shell")));

        Parent students = onFx(() -> ViewManager.load("students"));
        assertEquals(6, table(students).getItems().size());   // student1 + 5 демо-студентов

        Parent teachers = onFx(() -> ViewManager.load("teachers"));
        assertEquals(3, table(teachers).getItems().size());

        // раздел второго участника пока заглушка, но открывается
        Parent schedule = onFx(() -> ViewManager.load("schedule"));
        assertTrue(schedule.lookupAll(".label").stream()
                .anyMatch(n -> I18n.get("nav.schedule").equals(((Label) n).getText())));
    }

    @Test
    void teacherOpensGradebookAndStudentsReadOnly() throws Exception {
        AppContext.get().auth.login("teacher1", "teacher12345");
        assertNotNull(onFx(() -> ViewManager.load("shell")));
        Parent gradebook = onFx(() -> ViewManager.load("gradebook"));
        // списки выбора заполнены: курсы, группы и текущий семестр читаются из базы
        assertEquals(3, ((javafx.scene.control.ComboBox<?>) gradebook.lookup("#courseBox")).getItems().size());
        assertEquals(2, ((javafx.scene.control.ComboBox<?>) gradebook.lookup("#groupBox")).getItems().size());
        assertNotNull(((javafx.scene.control.ComboBox<?>) gradebook.lookup("#semesterBox")).getValue());

        Parent students = onFx(() -> ViewManager.load("students"));
        assertFalse(students.lookup("#addButton").isVisible());   // преподаватель только смотрит
    }

    @Test
    void studentSeesOwnGradesAndGpa() throws Exception {
        AppContext.get().auth.login("student1", "student12345");
        assertNotNull(onFx(() -> ViewManager.load("shell")));

        Parent myGrades = onFx(() -> ViewManager.load("mygrades"));
        assertEquals(8, table(myGrades).getItems().size());   // 3 + 3 + 2 оценки
        Label gpa = (Label) myGrades.lookup("#gpaLabel");
        assertFalse("0.00".equals(gpa.getText()));
    }
}
