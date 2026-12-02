package kz.ums.model;

/**
 * Учебный курс (пән). Название хранится на двух языках: казахском и русском.
 */
public final class Course extends BaseEntity {

    public static final int MIN_CREDITS = 1;
    public static final int MAX_CREDITS = 10;

    private String code;
    private String nameKk;
    private String nameRu;
    private int credits;
    private int lectureHours;
    private int practiceHours;
    private int labHours;
    private String department;

    public Course(String code, String nameKk, String nameRu, int credits,
                  int lectureHours, int practiceHours, int labHours, String department) {
        setCode(code);
        setNameKk(nameKk);
        setNameRu(nameRu);
        setCredits(credits);
        setLectureHours(lectureHours);
        setPracticeHours(practiceHours);
        setLabHours(labHours);
        setDepartment(department);
    }

    public String getCode() {
        return code;
    }

    /** Код курса, например CS101: без пробелов, сохраняется в верхнем регистре. */
    public void setCode(String code) {
        String value = requireText(code, "Код курса");
        if (value.contains(" ")) {
            throw new IllegalArgumentException("Код курса не должен содержать пробелов: " + value);
        }
        this.code = value.toUpperCase();
    }

    public String getNameKk() {
        return nameKk;
    }

    public void setNameKk(String nameKk) {
        this.nameKk = requireText(nameKk, "Название (kk)");
    }

    public String getNameRu() {
        return nameRu;
    }

    public void setNameRu(String nameRu) {
        this.nameRu = requireText(nameRu, "Название (ru)");
    }

    public int getCredits() {
        return credits;
    }

    public void setCredits(int credits) {
        if (credits < MIN_CREDITS || credits > MAX_CREDITS) {
            throw new IllegalArgumentException(
                    "Кредиты должны быть от " + MIN_CREDITS + " до " + MAX_CREDITS + ": " + credits);
        }
        this.credits = credits;
    }

    public int getLectureHours() {
        return lectureHours;
    }

    public void setLectureHours(int lectureHours) {
        this.lectureHours = requireNotNegative(lectureHours, "Часы лекций");
    }

    public int getPracticeHours() {
        return practiceHours;
    }

    public void setPracticeHours(int practiceHours) {
        this.practiceHours = requireNotNegative(practiceHours, "Часы практик");
    }

    public int getLabHours() {
        return labHours;
    }

    public void setLabHours(int labHours) {
        this.labHours = requireNotNegative(labHours, "Часы лабораторных");
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = requireText(department, "Кафедра");
    }

    /** Всего аудиторных часов по курсу. */
    public int getTotalHours() {
        return lectureHours + practiceHours + labHours;
    }

    @Override
    public String toString() {
        return code + " " + nameRu + " (" + credits + " кр.)";
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " не может быть пустым");
        }
        return value.trim();
    }

    private static int requireNotNegative(int value, String field) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " не может быть отрицательным: " + value);
        }
        return value;
    }
}
