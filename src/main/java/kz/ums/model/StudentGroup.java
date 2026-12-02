package kz.ums.model;

/** Учебная группа. Полную модель делает владелец модуля групп. */
public class StudentGroup extends BaseEntity {

    private String code;
    private String specialty;
    private int admissionYear;

    public StudentGroup() {
    }

    public StudentGroup(String code, String specialty, int admissionYear) {
        this.code = code;
        this.specialty = specialty;
        this.admissionYear = admissionYear;
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }

    public int getAdmissionYear() { return admissionYear; }
    public void setAdmissionYear(int admissionYear) { this.admissionYear = admissionYear; }
}
