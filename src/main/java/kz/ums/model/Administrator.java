package kz.ums.model;

/** Администратор университета. */
public class Administrator extends Person {

    private String officeName;

    public Administrator() {
    }

    public Administrator(String lastName, String firstName, String middleName, String iin, String officeName) {
        super(lastName, firstName, middleName, iin);
        this.officeName = officeName;
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }

    @Override
    public String describe() {
        return "Администратор " + getShortName() + ", " + officeName;
    }

    public String getOfficeName() { return officeName; }
    public void setOfficeName(String officeName) { this.officeName = officeName; }
}
