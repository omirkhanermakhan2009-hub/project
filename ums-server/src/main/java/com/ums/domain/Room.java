package com.ums.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "rooms")
public class Room extends BaseEntity {

    private String number;
    private String building;
    private Integer capacity;
    /** Тип аудитории: например, LECTURE или LAB */
    private String type;

    protected Room() {
    }

    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }
    public String getBuilding() { return building; }
    public void setBuilding(String building) { this.building = building; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
}
