package kz.ums.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import kz.ums.AppContext;
import kz.ums.exception.ScheduleConflictException;
import kz.ums.model.Course;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.Room;
import kz.ums.model.Semester;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;
import kz.ums.service.AccessPolicy;
import kz.ums.service.SessionContext;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.time.DayOfWeek;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Экран «Расписание»: сетка «день × пара». Админ выбирает, чьё расписание смотреть (группа,
 * преподаватель, аудитория), ставит, переносит и удаляет занятия. Студент и преподаватель видят
 * только своё (ScheduleService.mySchedule). Экран не знает, как ищутся конфликты: он вызывает
 * schedule.place(), а если сервис отказал — показывает список конфликтов и подсвечивает ячейку.
 */
public class ScheduleController {

    /** Чьё расписание показывать (только у админа). */
    enum Mode { GROUP, TEACHER, ROOM }

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private GridPane grid;
    @FXML private ComboBox<Semester> semesterBox;
    @FXML private ComboBox<Mode> modeBox;
    @FXML private ComboBox<StudentGroup> groupBox;
    @FXML private ComboBox<Teacher> teacherBox;
    @FXML private ComboBox<Room> roomBox;
    @FXML private ToggleButton allWeeks;
    @FXML private ToggleButton oddWeeks;
    @FXML private ToggleButton evenWeeks;
    @FXML private Button addButton;
    @FXML private Button moveButton;
    @FXML private Button removeButton;
    @FXML private Label hintLabel;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();
    private final boolean admin = AccessPolicy.can(Permission.MANAGE_SCHEDULE);
    private final Map<Long, Teacher> teachers = new HashMap<>();
    /** Ячейка сетки по id слота — чтобы класть туда занятия и подсвечивать конфликт. */
    private final Map<Long, VBox> cells = new HashMap<>();
    private List<TimeSlot> slots = List.of();
    private Lesson selected;
    private VBox selectedCard;

    @FXML
    private void initialize() {
        try {
            for (Teacher t : ctx.teachers.findAll()) {
                teachers.put(t.getId(), t);
            }
            slots = ctx.timeSlots.findAll();
            buildGrid();

            semesterBox.setItems(FXCollections.observableArrayList(ctx.semesters.findAll()));
            semesterBox.setConverter(FormDialog.converter(Semester::toString));
            semesterBox.setValue(ctx.semesters.findCurrent().orElse(
                    semesterBox.getItems().isEmpty() ? null : semesterBox.getItems().get(0)));
            semesterBox.valueProperty().addListener((obs, old, now) -> reload());

            ToggleGroup weeks = new ToggleGroup();
            for (ToggleButton b : List.of(allWeeks, oddWeeks, evenWeeks)) {
                b.setToggleGroup(weeks);
            }
            weeks.selectedToggleProperty().addListener((obs, old, now) -> {
                if (now == null) {
                    old.setSelected(true);   // одна кнопка всегда нажата
                } else {
                    reload();
                }
            });

            setUpViewChoice();
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
        updateButtons();
        reload();
    }

    /** Админ выбирает вид и объект; у студента и преподавателя этих списков нет — только своё расписание. */
    private void setUpViewChoice() {
        for (javafx.scene.Node n : List.of(modeBox, groupBox, teacherBox, roomBox, addButton, moveButton, removeButton)) {
            Screens.setShown(n, admin);
        }
        if (!admin) {
            Role role = SessionContext.getInstance().getRole();
            hintLabel.setText(I18n.get(role == Role.TEACHER ? "schedule.hint.teacher" : "schedule.hint.student"));
            return;
        }
        hintLabel.setText(I18n.get("schedule.hint.admin"));
        modeBox.setItems(FXCollections.observableArrayList(Mode.values()));
        modeBox.setConverter(FormDialog.converter(m -> I18n.get("schedule.mode." + m)));
        modeBox.setValue(Mode.GROUP);
        modeBox.valueProperty().addListener((obs, old, now) -> {
            showModeBox();
            reload();
        });

        groupBox.setItems(FXCollections.observableArrayList(ctx.groups.findAll()));
        groupBox.setConverter(FormDialog.converter(StudentGroup::getCode));
        teacherBox.setItems(FXCollections.observableArrayList(teachers.values()));
        teacherBox.setConverter(FormDialog.converter(Teacher::getShortName));
        roomBox.setItems(FXCollections.observableArrayList(ctx.rooms.findAll()));
        roomBox.setConverter(FormDialog.converter(Room::toString));
        for (ComboBox<?> box : List.of(groupBox, teacherBox, roomBox)) {
            if (!box.getItems().isEmpty()) {
                box.getSelectionModel().selectFirst();
            }
            box.valueProperty().addListener((obs, old, now) -> reload());
        }
        showModeBox();
    }

    private void showModeBox() {
        Mode mode = modeBox.getValue();
        Screens.setShown(groupBox, mode == Mode.GROUP);
        Screens.setShown(teacherBox, mode == Mode.TEACHER);
        Screens.setShown(roomBox, mode == Mode.ROOM);
    }

    // ---------- сетка ----------

    /** Столбцы — дни, строки — пары; в каждой ячейке VBox, куда кладутся карточки занятий. */
    private void buildGrid() {
        grid.getChildren().clear();
        grid.getColumnConstraints().clear();
        cells.clear();
        TreeSet<DayOfWeek> days = new TreeSet<>();
        TreeSet<Integer> pairs = new TreeSet<>();
        for (TimeSlot s : slots) {
            days.add(s.getDayOfWeek());
            pairs.add(s.getPairNumber());
        }
        List<DayOfWeek> dayList = new ArrayList<>(days);
        List<Integer> pairList = new ArrayList<>(pairs);

        // первый столбец — номера пар, остальное место делится между днями поровну
        ColumnConstraints first = new ColumnConstraints();
        first.setPercentWidth(9);
        grid.getColumnConstraints().add(first);
        for (int i = 0; i < dayList.size(); i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(91.0 / dayList.size());
            c.setMinWidth(120);
            grid.getColumnConstraints().add(c);
            Label day = new Label(I18n.get("day." + dayList.get(i)));
            day.getStyleClass().add("grid-header");
            day.setMaxWidth(Double.MAX_VALUE);
            grid.add(day, i + 1, 0);
        }
        for (TimeSlot s : slots) {
            int row = pairList.indexOf(s.getPairNumber()) + 1;
            int col = dayList.indexOf(s.getDayOfWeek()) + 1;
            if (col == 1) {
                Label pair = new Label(I18n.format("schedule.pair", s.getPairNumber())
                        + "\n" + TIME.format(s.getStart()) + "–" + TIME.format(s.getEnd()));
                pair.getStyleClass().add("grid-pair");
                grid.add(pair, 0, row);
            }
            VBox cell = new VBox(4);
            cell.getStyleClass().add("grid-cell");
            cell.setMinHeight(64);
            grid.add(cell, col, row);
            cells.put(s.getId(), cell);
        }
    }

    private void reload() {
        selected = null;
        selectedCard = null;
        updateButtons();
        for (VBox cell : cells.values()) {
            cell.getChildren().clear();
            cell.getStyleClass().remove("cell-conflict");
        }
        Semester semester = semesterBox.getValue();
        if (semester == null) {
            return;
        }
        try {
            Map<DayOfWeek, List<Lesson>> week = load(semester.getId());
            WeekParity filter = oddWeeks.isSelected() ? WeekParity.ODD
                    : evenWeeks.isSelected() ? WeekParity.EVEN : WeekParity.ALL;
            for (List<Lesson> day : week.values()) {
                for (Lesson lesson : day) {
                    VBox cell = cells.get(lesson.getTimeSlot().getId());
                    // «нечётная неделя» показывает занятия ODD и ALL: те, что в эту неделю реально идут
                    if (cell != null && lesson.getWeekParity().intersects(filter)) {
                        cell.getChildren().add(card(lesson));
                    }
                }
            }
            Screens.hide(messageLabel);
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
    }

    private Map<DayOfWeek, List<Lesson>> load(Long semesterId) {
        if (!admin) {
            return ctx.schedule.mySchedule(semesterId);
        }
        return switch (modeBox.getValue()) {
            case GROUP -> groupBox.getValue() == null ? Map.of()
                    : ctx.schedule.lessonsForGroup(groupBox.getValue().getId(), semesterId);
            case TEACHER -> teacherBox.getValue() == null ? Map.of()
                    : ctx.schedule.lessonsForTeacher(teacherBox.getValue().getId(), semesterId);
            case ROOM -> roomBox.getValue() == null ? Map.of()
                    : ctx.schedule.lessonsForRoom(roomBox.getValue().getId(), semesterId);
        };
    }

    /**
     * Карточка занятия. Вид берётся у самого объекта: lesson.getType() — абстрактный метод, у лекции,
     * практики и лабораторной своя версия. По нему — цвет (CSS-класс) и подпись «ЛЕК / ПР / ЛАБ»,
     * чтобы вид был понятен не только по цвету.
     */
    private VBox card(Lesson lesson) {
        LessonType type = lesson.getType();
        Label head = new Label(I18n.get("lesson.short." + type) + " · " + lesson.getCourse().getCode());
        head.getStyleClass().add("lesson-head");
        Label where = new Label(lesson.getRoom().toString() + " · " + secondLine(lesson));
        where.setWrapText(true);   // фамилия преподавателя переносится на новую строку, а не обрезается
        Label parity = new Label(lesson.getWeekParity() == WeekParity.ALL ? ""
                : I18n.get(lesson.getWeekParity().getLabelKey()));
        parity.getStyleClass().add("lesson-parity");
        VBox card = new VBox(1, head, where);
        if (lesson.getWeekParity() != WeekParity.ALL) {
            card.getChildren().add(parity);
        }
        card.getStyleClass().addAll("lesson-card", "lesson-" + type.name().toLowerCase());
        card.setAlignment(Pos.TOP_LEFT);
        card.setOnMouseClicked(e -> select(lesson, card));
        return card;
    }

    /** Вторая строка карточки: в виде «по группе» важен преподаватель, в остальных — группа. */
    private String secondLine(Lesson lesson) {
        boolean byGroup = admin ? modeBox.getValue() == Mode.GROUP
                : SessionContext.getInstance().getRole() == Role.STUDENT;
        if (byGroup) {
            Teacher t = teachers.get(lesson.getTeacherId());
            return t == null ? "#" + lesson.getTeacherId() : t.getShortName();
        }
        return lesson.getGroup().getCode();
    }

    private void select(Lesson lesson, VBox card) {
        if (selectedCard != null) {
            selectedCard.getStyleClass().remove("selected");
        }
        selected = lesson;
        selectedCard = card;
        card.getStyleClass().add("selected");
        updateButtons();
    }

    private void updateButtons() {
        moveButton.setDisable(selected == null);
        removeButton.setDisable(selected == null);
    }

    // ---------- изменения (только ADMIN) ----------

    @FXML
    private void onAdd() {
        Semester semester = semesterBox.getValue();
        if (semester == null) {
            return;
        }
        FormDialog form = new FormDialog("schedule.add");
        ComboBox<Course> course = form.combo("schedule.form.course", ctx.courses.findAll(), Course::toString, null);
        ComboBox<LessonType> type = form.combo("schedule.form.type", Arrays.asList(LessonType.values()),
                t -> I18n.get(t.getLabelKey()), LessonType.LECTURE);
        ComboBox<Teacher> teacher = form.combo("schedule.form.teacher", List.copyOf(teachers.values()),
                Teacher::getShortName, admin && modeBox.getValue() == Mode.TEACHER ? teacherBox.getValue() : null);
        ComboBox<StudentGroup> group = form.combo("schedule.form.group", ctx.groups.findAll(), StudentGroup::getCode,
                modeBox.getValue() == Mode.GROUP ? groupBox.getValue() : null);
        ComboBox<Room> room = form.combo("schedule.form.room", ctx.rooms.findAll(), Room::toString,
                modeBox.getValue() == Mode.ROOM ? roomBox.getValue() : null);
        ComboBox<TimeSlot> slot = form.combo("schedule.form.slot", slots, this::slotText, null);
        ComboBox<WeekParity> parity = form.combo("schedule.form.parity", Arrays.asList(WeekParity.values()),
                p -> I18n.get(p.getLabelKey()), WeekParity.ALL);

        if (form.show(f -> {
            Course c = f.required(course);
            LessonType t = f.required(type);
            Teacher te = f.required(teacher);
            StudentGroup g = f.required(group);
            Room r = f.required(room);
            TimeSlot s = f.required(slot);
            WeekParity p = f.required(parity);
            if (f.hasProblems()) {
                return;
            }
            Lesson lesson = Lesson.create(t, c, te.getId(), g, r, s, p, semester);
            try {
                ctx.schedule.place(lesson);
            } catch (ScheduleConflictException e) {
                highlight(s);   // ячейка, куда не удалось поставить, — красная (если она на экране)
                throw e;        // форма покажет список конфликтов текстом
            }
        })) {
            reload();
        }
    }

    @FXML
    private void onMove() {
        Lesson lesson = selected;
        if (lesson == null) {
            return;
        }
        FormDialog form = new FormDialog("schedule.move");
        ComboBox<TimeSlot> slot = form.combo("schedule.form.slot", slots, this::slotText, lesson.getTimeSlot());
        ComboBox<Room> room = form.combo("schedule.form.room", ctx.rooms.findAll(), Room::toString, lesson.getRoom());
        if (form.show(f -> {
            TimeSlot s = f.required(slot);
            Room r = f.required(room);
            if (f.hasProblems()) {
                return;
            }
            try {
                ctx.schedule.move(lesson.getId(), s, r);
            } catch (ScheduleConflictException e) {
                highlight(s);
                throw e;
            }
        })) {
            reload();
        }
    }

    @FXML
    private void onRemove() {
        Lesson lesson = selected;
        if (lesson == null || !Dialogs.confirm(I18n.format("schedule.remove.confirm", lesson.getCourse().getCode(),
                slotText(lesson.getTimeSlot())))) {
            return;
        }
        try {
            ctx.schedule.remove(lesson.getId());
            reload();
        } catch (RuntimeException e) {
            Dialogs.error(Dialogs.messageOf(e));
        }
    }

    private void highlight(TimeSlot slot) {
        VBox cell = slot == null ? null : cells.get(slot.getId());
        if (cell != null && !cell.getStyleClass().contains("cell-conflict")) {
            cell.getStyleClass().add("cell-conflict");
        }
    }

    private String slotText(TimeSlot s) {
        return I18n.get("day." + s.getDayOfWeek()) + ", " + I18n.format("schedule.pair", s.getPairNumber())
                + " (" + TIME.format(s.getStart()) + ")";
    }
}
