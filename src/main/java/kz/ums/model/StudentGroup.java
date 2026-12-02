package kz.ums.model;

import java.time.Year;

/**
 * Академическая группа (топ), например SE-2401.
 */
public final class StudentGroup extends BaseEntity {

    public static final int MIN_ADMISSION_YEAR = 2000;

    private String code;
    private String specialty;
    private int admissionYear;
    private Long curatorId; // id преподавателя-куратора; может быть null, если куратор не назначен

    public StudentGroup(String code, String specialty, int admissionYear, Long curatorId) {
        setCode(code);
        setSpecialty(specialty);
        setAdmissionYear(admissionYear);
        setCuratorId(curatorId);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Код группы не может быть пустым");
        }
        this.code = code.trim().toUpperCase();
    }

    public String getSpecialty() {
        return specialty;
    }

    public void setSpecialty(String specialty) {
        if (specialty == null || specialty.isBlank()) {
            throw new IllegalArgumentException("Специальность не может быть пустой");
        }
        this.specialty = specialty.trim();
    }

    public int getAdmissionYear() {
        return admissionYear;
    }

    /** Год набора: не раньше 2000 и не позже следующего года (набор объявляют заранее). */
    public void setAdmissionYear(int admissionYear) {
        int maxYear = Year.now().getValue() + 1;
        if (admissionYear < MIN_ADMISSION_YEAR || admissionYear > maxYear) {
            throw new IllegalArgumentException(
                    "Год набора должен быть от " + MIN_ADMISSION_YEAR + " до " + maxYear + ": " + admissionYear);
        }
        this.admissionYear = admissionYear;
    }

    public Long getCuratorId() {
        return curatorId;
    }

    public void setCuratorId(Long curatorId) {
        if (curatorId != null && curatorId <= 0) {
            throw new IllegalArgumentException("Неверный id куратора: " + curatorId);
        }
        this.curatorId = curatorId;
    }

    @Override
    public String toString() {
        return code;
    }
}
