package kz.ums.model;

/** Преподаватель. */
public class Teacher extends Person {

    private String department;
    private String position;
    private String degree;
    private int weeklyHours;

    public Teacher() {
    }

    /** ИИН в старом конструкторе не было: контракт 2а сохранён, ИИН задаётся сеттером. */
    public Teacher(String lastName, String firstName, String middleName, String department) {
        setLastName(lastName);
        setFirstName(firstName);
        setMiddleName(middleName);
        this.department = department;
    }

    @Override
    public Role getRole() {
        return Role.TEACHER;
    }

    @Override
    public String describe() {
        return "Преподаватель " + getShortName() + ", кафедра " + department
                + (position == null ? "" : ", " + position);
    }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }

    public String getDegree() { return degree; }
    public void setDegree(String degree) { this.degree = degree; }

    public int getWeeklyHours() { return weeklyHours; }

    public void setWeeklyHours(int weeklyHours) {
        if (weeklyHours < 0) {
            throw new IllegalArgumentException(kz.ums.util.I18n.get("err.teacher.hours"));
        }
        this.weeklyHours = weeklyHours;
    }
}
