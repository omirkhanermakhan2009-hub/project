package kz.ums.model;

/** Преподаватель. Пока только поля. */
public class Teacher extends BaseEntity {

    private String lastName;
    private String firstName;
    private String middleName;
    private String department;

    public Teacher() {
    }

    public Teacher(String lastName, String firstName, String middleName, String department) {
        this.lastName = lastName;
        this.firstName = firstName;
        this.middleName = middleName;
        this.department = department;
    }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getMiddleName() { return middleName; }
    public void setMiddleName(String middleName) { this.middleName = middleName; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
}
