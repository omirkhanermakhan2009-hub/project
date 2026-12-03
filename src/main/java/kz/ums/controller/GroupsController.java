package kz.ums.controller;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import kz.ums.AppContext;
import kz.ums.exception.DuplicateCodeException;
import kz.ums.model.Student;
import kz.ums.model.StudentGroup;
import kz.ums.model.Teacher;
import kz.ums.service.GroupService;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Экран «Группы»: слева таблица групп, справа карточка выбранной группы со списком студентов.
 * Добавить студента в группу и перевести в другую — через StudentProvider.assignToGroup лидера.
 */
public class GroupsController {

    @FXML private TableView<StudentGroup> table;
    @FXML private TableColumn<StudentGroup, String> codeColumn;
    @FXML private TableColumn<StudentGroup, String> specialtyColumn;
    @FXML private TableColumn<StudentGroup, String> yearColumn;
    @FXML private TableColumn<StudentGroup, String> curatorColumn;
    @FXML private TableView<Student> studentsTable;
    @FXML private TableColumn<Student, String> studentNameColumn;
    @FXML private TableColumn<Student, String> studentStatusColumn;
    @FXML private TextField searchField;
    @FXML private ComboBox<GroupService.SortField> sortBox;
    @FXML private ToggleButton descToggle;
    @FXML private Button addButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Button addStudentButton;
    @FXML private Button moveStudentButton;
    @FXML private Label cardTitle;
    @FXML private Label countLabel;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();
    private final Map<Long, Teacher> teachers = new HashMap<>();

    @FXML
    private void initialize() {
        table.setPlaceholder(new Label(I18n.get("common.empty")));
        studentsTable.setPlaceholder(new Label(I18n.get("groups.card.empty")));
        codeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCode()));
        specialtyColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getSpecialty()));
        yearColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getAdmissionYear())));
        curatorColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(curatorName(c.getValue().getCuratorId())));
        studentNameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(fullName(c.getValue())));
        studentStatusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                I18n.get("status." + c.getValue().getStatus())));

        sortBox.setItems(FXCollections.observableArrayList(GroupService.SortField.values()));
        sortBox.setConverter(FormDialog.converter(f -> I18n.get("groups.sort." + f)));
        sortBox.setValue(GroupService.SortField.CODE);
        sortBox.setOnAction(e -> reload());
        searchField.textProperty().addListener((obs, old, now) -> reload());
        Screens.bindSelection(table, editButton, deleteButton, addStudentButton);
        moveStudentButton.disableProperty().bind(studentsTable.getSelectionModel().selectedItemProperty().isNull());
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> showCard(now));
        table.setRowFactory(tv -> {
            TableRow<StudentGroup> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    onEdit();
                }
            });
            return row;
        });

        try {
            for (Teacher t : ctx.teachers.findAll()) {
                teachers.put(t.getId(), t);
            }
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
        onSortChanged();
    }

    @FXML
    private void onSortChanged() {
        descToggle.setText(I18n.get(descToggle.isSelected() ? "sort.desc" : "sort.asc"));
        reload();
    }

    @FXML
    private void onAdd() {
        if (showForm(null)) {
            reload();
        }
    }

    @FXML
    private void onEdit() {
        StudentGroup selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && showForm(selected)) {
            reload();
        }
    }

    @FXML
    private void onDelete() {
        StudentGroup selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || !Dialogs.confirm(I18n.format("groups.delete.confirm", selected.getCode()))) {
            return;
        }
        try {
            ctx.groups.delete(selected.getId());
            reload();
        } catch (Exception e) {
            Dialogs.error(Dialogs.messageOf(e));   // EntityInUseException: в группе есть студенты или занятия
        }
    }

    /** Добавить в выбранную группу студента из другой группы или без группы. */
    @FXML
    private void onAddStudent() {
        StudentGroup group = table.getSelectionModel().getSelectedItem();
        if (group == null) {
            return;
        }
        List<Student> others = new ArrayList<>();
        for (Student s : ctx.students.findAll()) {
            if (!group.getId().equals(s.getGroupId())) {
                others.add(s);
            }
        }
        FormDialog form = new FormDialog("groups.addStudent");
        ComboBox<Student> student = form.combo("groups.form.student", others, GroupsController::fullName, null);
        if (form.show(f -> {
            Student chosen = f.required(student);
            if (chosen != null) {
                ctx.students.assignToGroup(chosen.getId(), group.getId());
            }
        })) {
            showCard(group);
        }
    }

    /** Перевести выбранного студента в другую группу. */
    @FXML
    private void onMoveStudent() {
        StudentGroup group = table.getSelectionModel().getSelectedItem();
        Student student = studentsTable.getSelectionModel().getSelectedItem();
        if (group == null || student == null) {
            return;
        }
        List<StudentGroup> targets = new ArrayList<>(ctx.groups.findAll());
        targets.removeIf(g -> g.getId().equals(group.getId()));
        FormDialog form = new FormDialog("groups.moveStudent");
        ComboBox<StudentGroup> target = form.combo("groups.form.target", targets, StudentGroup::getCode, null);
        if (form.show(f -> {
            StudentGroup chosen = f.required(target);
            if (chosen != null) {
                ctx.students.assignToGroup(student.getId(), chosen.getId());
            }
        })) {
            showCard(group);
        }
    }

    private boolean showForm(StudentGroup existing) {
        FormDialog form = new FormDialog(existing == null ? "groups.add" : "groups.edit");
        TextField code = form.text("groups.col.code", existing == null ? "" : existing.getCode());
        TextField specialty = form.text("groups.col.specialty", existing == null ? "" : existing.getSpecialty());
        TextField year = form.text("groups.col.year", existing == null ? "" : String.valueOf(existing.getAdmissionYear()));
        List<Teacher> curators = new ArrayList<>();
        curators.add(null);   // «без куратора»
        curators.addAll(teachers.values());
        ComboBox<Teacher> curator = form.combo("groups.col.curator", curators, Teacher::getShortName,
                existing == null || existing.getCuratorId() == null ? null : teachers.get(existing.getCuratorId()));

        return form.show(f -> {
            StudentGroup draft = new StudentGroup("NEW", "-", StudentGroup.MIN_ADMISSION_YEAR, null);
            f.check(code, () -> draft.setCode(code.getText()));
            f.check(specialty, () -> draft.setSpecialty(specialty.getText()));
            Integer y = f.number(year);
            if (y != null) {
                f.check(year, () -> draft.setAdmissionYear(y));
            }
            draft.setCuratorId(curator.getValue() == null ? null : curator.getValue().getId());
            if (f.hasProblems()) {
                return;
            }
            try {
                if (existing == null) {
                    ctx.groups.create(draft);
                } else {
                    draft.setId(existing.getId());
                    ctx.groups.update(draft);
                }
            } catch (DuplicateCodeException e) {
                f.mark(code, e.getMessage());
            }
        });
    }

    private void showCard(StudentGroup group) {
        if (group == null) {
            cardTitle.setText(I18n.get("groups.card.choose"));
            studentsTable.getItems().clear();
            return;
        }
        try {
            List<Student> list = ctx.students.findByGroup(group.getId());
            cardTitle.setText(I18n.format("groups.card.title", group.getCode(), list.size()));
            studentsTable.setItems(FXCollections.observableArrayList(list));
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
    }

    private void reload() {
        try {
            StudentGroup selected = table.getSelectionModel().getSelectedItem();
            List<StudentGroup> found = ctx.groups.search(searchField.getText());
            List<StudentGroup> sorted = GroupService.sort(found, sortBox.getValue(), !descToggle.isSelected());
            table.setItems(FXCollections.observableArrayList(sorted));
            if (selected != null) {
                sorted.stream().filter(g -> g.getId().equals(selected.getId())).findFirst()
                        .ifPresent(g -> table.getSelectionModel().select(g));
            }
            countLabel.setText(I18n.format("common.count", sorted.size()));
            Screens.hide(messageLabel);
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
    }

    private String curatorName(Long id) {
        Teacher t = id == null ? null : teachers.get(id);
        return t == null ? I18n.get("common.none") : t.getShortName();
    }

    private static String fullName(Student s) {
        return s.getLastName() + " " + s.getFirstName() + (s.getMiddleName() == null ? "" : " " + s.getMiddleName());
    }
}
