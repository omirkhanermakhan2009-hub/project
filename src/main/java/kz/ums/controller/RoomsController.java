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
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.service.RoomService;
import kz.ums.util.I18n;
import kz.ums.view.Dialogs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Экран «Аудитории»: поиск, фильтр по типу и вместимости, сортировка, добавить, изменить, удалить. */
public class RoomsController {

    @FXML private TableView<Room> table;
    @FXML private TableColumn<Room, String> numberColumn;
    @FXML private TableColumn<Room, String> typeColumn;
    @FXML private TableColumn<Room, String> capacityColumn;
    @FXML private TableColumn<Room, String> equipmentColumn;
    @FXML private TextField searchField;
    @FXML private ComboBox<RoomType> typeBox;
    @FXML private TextField capacityField;
    @FXML private ComboBox<RoomService.SortField> sortBox;
    @FXML private ToggleButton descToggle;
    @FXML private Button addButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Label countLabel;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();

    @FXML
    private void initialize() {
        table.setPlaceholder(new Label(I18n.get("common.empty")));
        numberColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().toString()));
        typeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(I18n.get(c.getValue().getType().getLabelKey())));
        capacityColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getCapacity())));
        equipmentColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEquipment()));

        // null в списке типов — «все типы»
        List<RoomType> types = new ArrayList<>();
        types.add(null);
        types.addAll(Arrays.asList(RoomType.values()));
        typeBox.setItems(FXCollections.observableArrayList(types));
        typeBox.setConverter(FormDialog.converter(t -> I18n.get(t.getLabelKey())));
        typeBox.setButtonCell(FormDialog.cell(t -> I18n.get(t.getLabelKey()), I18n.get("rooms.allTypes")));
        typeBox.setCellFactory(l -> FormDialog.cell(t -> I18n.get(t.getLabelKey()), I18n.get("rooms.allTypes")));
        typeBox.setPromptText(I18n.get("rooms.allTypes"));
        typeBox.setOnAction(e -> reload());

        sortBox.setItems(FXCollections.observableArrayList(RoomService.SortField.values()));
        sortBox.setConverter(FormDialog.converter(f -> I18n.get("rooms.sort." + f)));
        sortBox.setValue(RoomService.SortField.NUMBER);
        sortBox.setOnAction(e -> reload());
        searchField.textProperty().addListener((obs, old, now) -> reload());
        capacityField.textProperty().addListener((obs, old, now) -> reload());
        Screens.bindSelection(table, editButton, deleteButton);
        table.setRowFactory(tv -> {
            TableRow<Room> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    onEdit();
                }
            });
            return row;
        });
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
        Room selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && showForm(selected)) {
            reload();
        }
    }

    @FXML
    private void onDelete() {
        Room selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || !Dialogs.confirm(I18n.format("rooms.delete.confirm", selected.toString()))) {
            return;
        }
        try {
            ctx.rooms.delete(selected.getId());
            reload();
        } catch (Exception e) {
            Dialogs.error(Dialogs.messageOf(e));   // EntityInUseException: в аудитории стоят занятия
        }
    }

    private boolean showForm(Room existing) {
        FormDialog form = new FormDialog(existing == null ? "rooms.add" : "rooms.edit");
        TextField building = form.text("rooms.form.building", existing == null ? "" : existing.getBuilding());
        TextField number = form.text("rooms.form.number", existing == null ? "" : existing.getNumber());
        TextField capacity = form.text("rooms.col.capacity", existing == null ? "" : String.valueOf(existing.getCapacity()));
        ComboBox<RoomType> type = form.combo("rooms.col.type", Arrays.asList(RoomType.values()),
                t -> I18n.get(t.getLabelKey()), existing == null ? null : existing.getType());
        TextField equipment = form.text("rooms.col.equipment", existing == null ? "" : existing.getEquipment());

        return form.show(f -> {
            Room draft = new Room("0", "-", 1, RoomType.LECTURE, "");   // черновик, как в форме курса
            f.check(building, () -> draft.setBuilding(building.getText()));
            f.check(number, () -> draft.setNumber(number.getText()));
            Integer cap = f.number(capacity);
            if (cap != null) {
                f.check(capacity, () -> draft.setCapacity(cap));
            }
            RoomType chosen = f.required(type);
            if (chosen != null) {
                draft.setType(chosen);
            }
            draft.setEquipment(equipment.getText());
            if (f.hasProblems()) {
                return;
            }
            try {
                if (existing == null) {
                    ctx.rooms.create(draft);
                } else {
                    draft.setId(existing.getId());
                    ctx.rooms.update(draft);
                }
            } catch (DuplicateCodeException e) {
                f.mark(number, e.getMessage());
            }
        });
    }

    private void reload() {
        int minCapacity;
        try {
            String text = capacityField.getText().trim();
            minCapacity = text.isEmpty() ? 0 : Integer.parseInt(text);
            capacityField.getStyleClass().remove("invalid");
        } catch (NumberFormatException e) {
            if (!capacityField.getStyleClass().contains("invalid")) {
                capacityField.getStyleClass().add("invalid");
            }
            return;
        }
        try {
            List<Room> found = ctx.rooms.search(searchField.getText(), typeBox.getValue(), minCapacity);
            List<Room> sorted = RoomService.sort(found, sortBox.getValue(), !descToggle.isSelected());
            table.setItems(FXCollections.observableArrayList(sorted));
            countLabel.setText(I18n.format("common.count", sorted.size()));
            Screens.hide(messageLabel);
        } catch (RuntimeException e) {
            Screens.show(messageLabel, Dialogs.messageOf(e));
        }
    }
}
