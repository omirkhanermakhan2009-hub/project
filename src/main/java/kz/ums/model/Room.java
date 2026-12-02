package kz.ums.model;

/**
 * Аудитория. Номер уникален только внутри корпуса: «101» может быть в корпусах A и B.
 */
public final class Room extends BaseEntity {

    private String number;
    private String building;
    private int capacity;
    private RoomType type;
    private String equipment; // необязательное описание: проектор, 25 ПК и т.п.

    public Room(String number, String building, int capacity, RoomType type, String equipment) {
        setNumber(number);
        setBuilding(building);
        setCapacity(capacity);
        setType(type);
        setEquipment(equipment);
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        if (number == null || number.isBlank()) {
            throw new IllegalArgumentException("Номер аудитории не может быть пустым");
        }
        this.number = number.trim();
    }

    public String getBuilding() {
        return building;
    }

    public void setBuilding(String building) {
        if (building == null || building.isBlank()) {
            throw new IllegalArgumentException("Корпус не может быть пустым");
        }
        this.building = building.trim();
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Вместимость должна быть больше 0: " + capacity);
        }
        this.capacity = capacity;
    }

    public RoomType getType() {
        return type;
    }

    public void setType(RoomType type) {
        if (type == null) {
            throw new IllegalArgumentException("Тип аудитории обязателен");
        }
        this.type = type;
    }

    public String getEquipment() {
        return equipment;
    }

    public void setEquipment(String equipment) {
        this.equipment = equipment == null ? "" : equipment.trim();
    }

    /** Поместится ли группа такого размера. */
    public boolean fits(int groupSize) {
        return groupSize <= capacity;
    }

    @Override
    public String toString() {
        return building + "-" + number;
    }
}
