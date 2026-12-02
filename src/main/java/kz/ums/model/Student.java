package kz.ums.model;

/** Студент. Пока только поля: лидер позже сделает Person и добавит проверки (не ломая этот контракт). */
public class Student extends BaseEntity {

    private String lastName;
    private String firstName;
    private String middleName;
    private String iin;
    private Long groupId;

    public Student() {
    }

    public Student(String lastName, String firstName, String middleName, String iin, Long groupId) {
        this.lastName = lastName;
        this.firstName = firstName;
        this.middleName = middleName;
        this.iin = iin;
        this.groupId = groupId;
    }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getMiddleName() { return middleName; }
    public void setMiddleName(String middleName) { this.middleName = middleName; }

    public String getIin() { return iin; }
    public void setIin(String iin) { this.iin = iin; }

    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
}
