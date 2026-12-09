package kz.ums.controller;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import kz.ums.AppContext;
import kz.ums.database.DemoDataLoader;
import kz.ums.exception.ScheduleConflictException;
import kz.ums.model.Course;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.model.Semester;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;
import kz.ums.report.Report;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.ViewManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Экраны второго участника на демо-базе: каждый загружается для своей роли и показывает данные.
 * Путь из задания «админ: создать курс → группу → поставить занятие → увидеть конфликт → выгрузить
 * отчёт» проходит через те же сервисы, что вызывают экраны. Без монитора тест пропускается.
 */
class FriendScreensTest {

    private static boolean fxAvailable;
    private RepositoryTestSupport support;
    private AppContext ctx;

    @BeforeAll
    static void startFx() {
        fxAvailable = FxSupport.isAvailable();   // общий запуск JavaFX: не зависает на сервере без экрана
    }

    @BeforeEach
    void setUp() throws Exception {
        assumeTrue(fxAvailable, "JavaFX недоступен (нет экрана)");
        support = new RepositoryTestSupport();
        AppContext.init(support.db);
        ctx = AppContext.get();
        new DemoDataLoader(support.db, ctx.hasher).load();
        I18n.setLanguage("ru");
    }

    @AfterEach
    void tearDown() throws Exception {
        SessionContext.getInstance().clear();
        I18n.setLanguage("ru");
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

    /**
     * Загружает экран и кладёт его в сцену: SplitPane и ScrollPane показывают своё содержимое
     * только после применения стилей, иначе lookup() его не найдёт.
     */
    private static Parent open(String name) throws Exception {
        return onFx(() -> inScene(ViewManager.load(name)));
    }

    private static Parent inScene(Parent root) {
        new Scene(root, 1180, 720);
        root.applyCss();
        root.layout();
        return root;
    }

    private static int rows(Parent root, String id) {
        return ((TableView<?>) root.lookup(id)).getItems().size();
    }

    private static long cards(Parent schedule) {
        return schedule.lookupAll(".lesson-card").size();
    }

    private Lesson lesson(Course c, Teacher t, StudentGroup g, Room r, DayOfWeek day, int pair, WeekParity p) {
        TimeSlot slot = ctx.timeSlots.find(day, pair).orElseThrow();
        Semester current = ctx.semesters.findCurrent().orElseThrow();
        return Lesson.create(LessonType.LECTURE, c, t.getId(), g, r, slot, p, current);
    }

    @Test
    void adminOpensReferenceScreensWithDemoData() throws Exception {
        ctx.auth.login("admin", "admin12345");
        assertEquals(3, rows(open("courses"), "#table"));
        assertEquals(2, rows(open("groups"), "#table"));
        ctx.rooms.create(new Room("101", "A", 120, RoomType.LECTURE, "проектор"));
        assertEquals(1, rows(open("rooms"), "#table"));

        Parent schedule = open("schedule");
        assertEquals(30, schedule.lookupAll(".grid-cell").size());   // 5 дней × 6 пар
        assertTrue(schedule.lookup("#addButton").isVisible());
    }

    @Test
    void adminPathCourseGroupLessonConflictReport(@TempDir Path dir) throws Exception {
        ctx.auth.login("admin", "admin12345");
        Course course = ctx.courses.create(new Course("DB201", "Дерекқор", "Базы данных", 5, 30, 15, 15, "ИТ"));
        StudentGroup group = ctx.groups.create(new StudentGroup("ИС-25", "Информационные системы", 2025, null));
        Room room = ctx.rooms.create(new Room("305", "B", 40, RoomType.LECTURE, ""));
        Teacher teacher = ctx.teachers.findAll().get(0);

        ctx.schedule.place(lesson(course, teacher, group, room, DayOfWeek.MONDAY, 1, WeekParity.ALL));
        // та же аудитория в то же время, но по нечётным неделям — всё равно конфликт (ALL против ODD)
        StudentGroup other = ctx.groups.findById(2L).orElseThrow();
        ScheduleConflictException conflict = assertThrows(ScheduleConflictException.class, () ->
                ctx.schedule.place(lesson(course, ctx.teachers.findAll().get(1), other, room,
                        DayOfWeek.MONDAY, 1, WeekParity.ODD)));
        assertTrue(conflict.getMessage().contains("B-305"), conflict.getMessage());

        // экран расписания группы ИС-25 показывает поставленное занятие
        Parent schedule = onFx(() -> {
            Parent root = ViewManager.load("schedule");
            @SuppressWarnings("unchecked")
            ComboBox<StudentGroup> box = (ComboBox<StudentGroup>) root.lookup("#groupBox");
            box.getItems().stream().filter(g -> g.getId().equals(group.getId())).findFirst()
                    .ifPresent(box::setValue);
            return inScene(root);
        });
        assertEquals(1, cards(schedule));

        // отчёт формируется на экране и выгружается
        Parent reports = onFx(() -> {
            Parent root = ViewManager.load("reports");
            ((Button) root.lookup("#generateButton")).fire();   // по умолчанию — рейтинг по GPA
            return inScene(root);
        });
        assertEquals(6, rows(reports, "#table"));
        assertTrue(reports.lookup("#chart").isVisible(), "у рейтинга есть график");
        assertFalse(((Button) reports.lookup("#csvButton")).isDisabled());

        Report rating = ctx.reports.gpaRating(null);
        Path csv = dir.resolve("rating.csv");
        rating.exportCsv(csv);
        assertTrue(Files.readString(csv, StandardCharsets.UTF_8).contains("Рейтинг по GPA"));
    }

    @Test
    void studentSeesOnlyOwnScheduleWithoutEditButtons() throws Exception {
        ctx.auth.login("admin", "admin12345");
        Room room = ctx.rooms.create(new Room("101", "A", 120, RoomType.LECTURE, ""));
        Course course = ctx.courses.findAll().get(0);
        StudentGroup mine = ctx.groups.findById(1L).orElseThrow();      // student1 учится в группе 1
        StudentGroup foreign = ctx.groups.findById(2L).orElseThrow();
        ctx.schedule.place(lesson(course, ctx.teachers.findAll().get(0), mine, room, DayOfWeek.MONDAY, 1, WeekParity.ALL));
        ctx.schedule.place(lesson(course, ctx.teachers.findAll().get(1), foreign, room, DayOfWeek.MONDAY, 2, WeekParity.ALL));
        ctx.auth.logout();

        ctx.auth.login("student1", "student12345");
        Parent schedule = open("schedule");
        assertEquals(1, cards(schedule));
        assertFalse(schedule.lookup("#addButton").isVisible());
        assertFalse(schedule.lookup("#modeBox").isVisible());
    }

    @Test
    void teacherChoosesOnlyHimselfForLoadReport() throws Exception {
        ctx.auth.login("teacher1", "teacher12345");
        Parent reports = open("reports");
        ComboBox<?> teachers = (ComboBox<?>) reports.lookup("#teacherBox");
        assertEquals(1, teachers.getItems().size());
        assertTrue(teachers.getValue() != null);
        BarChart<?, ?> chart = (BarChart<?, ?>) reports.lookup("#chart");
        assertFalse(chart.isVisible(), "до формирования отчёта графика нет");
    }

    @Test
    void failedReportClearsThePreviousOneAndDisablesExport() throws Exception {
        ctx.auth.login("admin", "admin12345");
        Parent reports = onFx(() -> {
            Parent root = ViewManager.load("reports");
            ((Button) root.lookup("#generateButton")).fire();   // рейтинг по GPA сформирован
            @SuppressWarnings("unchecked")
            ComboBox<ReportsController.Kind> kind = (ComboBox<ReportsController.Kind>) root.lookup("#kindBox");
            kind.setValue(ReportsController.Kind.RISK_GROUP);
            ((javafx.scene.control.TextField) root.lookup("#thresholdField")).setText("два");
            ((Button) root.lookup("#generateButton")).fire();   // неверный порог — отчёт не сформирован
            return inScene(root);
        });
        assertEquals(0, rows(reports, "#table"), "старый рейтинг убран с экрана");
        assertTrue(((Button) reports.lookup("#csvButton")).isDisabled(), "выгружать нечего");
        assertFalse(reports.lookup("#chart").isVisible());
        assertTrue(reports.lookup("#messageLabel").isVisible(), "видно, почему отчёт не сформирован");
    }

    @Test
    void scheduleInKazakh() throws Exception {
        I18n.setLanguage("kk");
        ctx.auth.login("admin", "admin12345");
        Parent schedule = open("schedule");
        boolean monday = false;
        for (Node n : schedule.lookupAll(".grid-header")) {
            monday |= "Дүйсенбі".equals(((Label) n).getText());
        }
        assertTrue(monday);
    }
}
