package com.ums.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "faculties")
public class Faculty extends BaseEntity {

    private String code;
    private String nameKz;
    private String nameRu;

    protected Faculty() {
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getNameKz() { return nameKz; }
    public void setNameKz(String nameKz) { this.nameKz = nameKz; }
    public String getNameRu() { return nameRu; }
    public void setNameRu(String nameRu) { this.nameRu = nameRu; }
}
