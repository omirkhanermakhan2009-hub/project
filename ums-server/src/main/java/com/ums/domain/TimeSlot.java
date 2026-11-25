package com.ums.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalTime;

/** Временной слот: номер пары в конкретный день недели (1 = понедельник). */
@Entity
@Table(name = "time_slots")
public class TimeSlot extends BaseEntity {

    private Integer dayOfWeek;
    private Integer pairNo;
    private LocalTime startTime;
    private LocalTime endTime;

    protected TimeSlot() {
    }

    public Integer getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(Integer dayOfWeek) { this.dayOfWeek = dayOfWeek; }
    public Integer getPairNo() { return pairNo; }
    public void setPairNo(Integer pairNo) { this.pairNo = pairNo; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
}
