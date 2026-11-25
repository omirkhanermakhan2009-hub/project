package com.ums.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Пән (дисциплина). */
@Entity
@Table(name = "courses")
public class Course extends BaseEntity {

    private String code;
    private String nameKz;
    private String nameRu;
    private BigDecimal credits;
    private Integer lectureHours;
    private Integer practiceHours;
    private Integer labHours;
    private String controlType;

    protected Course() {
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getNameKz() { return nameKz; }
    public void setNameKz(String nameKz) { this.nameKz = nameKz; }
    public String getNameRu() { return nameRu; }
    public void setNameRu(String nameRu) { this.nameRu = nameRu; }
    public BigDecimal getCredits() { return credits; }
    public void setCredits(BigDecimal credits) { this.credits = credits; }
    public Integer getLectureHours() { return lectureHours; }
    public void setLectureHours(Integer lectureHours) { this.lectureHours = lectureHours; }
    public Integer getPracticeHours() { return practiceHours; }
    public void setPracticeHours(Integer practiceHours) { this.practiceHours = practiceHours; }
    public Integer getLabHours() { return labHours; }
    public void setLabHours(Integer labHours) { this.labHours = labHours; }
    public String getControlType() { return controlType; }
    public void setControlType(String controlType) { this.controlType = controlType; }
}
