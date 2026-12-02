package kz.ums.model;

/** Курс (пән). Полную модель с проверками делает владелец модуля курсов. */
public class Course extends BaseEntity {

    private String code;
    private String nameKk;
    private String nameRu;
    private int credits;

    public Course() {
    }

    public Course(String code, String nameKk, String nameRu, int credits) {
        this.code = code;
        this.nameKk = nameKk;
        this.nameRu = nameRu;
        this.credits = credits;
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getNameKk() { return nameKk; }
    public void setNameKk(String nameKk) { this.nameKk = nameKk; }

    public String getNameRu() { return nameRu; }
    public void setNameRu(String nameRu) { this.nameRu = nameRu; }

    public int getCredits() { return credits; }
    public void setCredits(int credits) { this.credits = credits; }
}
