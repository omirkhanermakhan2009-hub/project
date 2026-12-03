package kz.ums.model;

import kz.ums.util.I18n;
import kz.ums.util.Validators;

import java.time.LocalDate;

/**
 * Человек в системе. Абстрактный класс: «просто человека» не бывает, это студент, преподаватель или администратор.
 * Поля приватные, а сеттеры не дают записать неверные данные (инкапсуляция).
 */
public abstract class Person extends BaseEntity {

    private String lastName;
    private String firstName;
    private String middleName;
    private String iin;
    private LocalDate birthDate;
    private String email;
    private String phone;

    protected Person() {
    }

    protected Person(String lastName, String firstName, String middleName, String iin) {
        setLastName(lastName);
        setFirstName(firstName);
        setMiddleName(middleName);
        setIin(iin);
    }

    /** Роль этого человека. Каждый подкласс отвечает по-своему (полиморфизм). */
    public abstract Role getRole();

    /** Короткое описание для списков и отчётов. */
    public abstract String describe();

    /** «Иванов И.И.» — для подписей в таблицах. */
    public String getShortName() {
        StringBuilder sb = new StringBuilder(lastName);
        if (firstName != null && !firstName.isEmpty()) {
            sb.append(' ').append(firstName.charAt(0)).append('.');
        }
        if (middleName != null && !middleName.isEmpty()) {
            sb.append(middleName.charAt(0)).append('.');
        }
        return sb.toString();
    }

    public String getLastName() { return lastName; }

    public void setLastName(String lastName) {
        if (Validators.isBlank(lastName)) {
            throw new IllegalArgumentException(I18n.get("err.person.lastName"));
        }
        this.lastName = lastName.trim();
    }

    public String getFirstName() { return firstName; }

    public void setFirstName(String firstName) {
        if (Validators.isBlank(firstName)) {
            throw new IllegalArgumentException(I18n.get("err.person.firstName"));
        }
        this.firstName = firstName.trim();
    }

    public String getMiddleName() { return middleName; }

    /** Отчество необязательно. */
    public void setMiddleName(String middleName) {
        this.middleName = Validators.isBlank(middleName) ? null : middleName.trim();
    }

    public String getIin() { return iin; }

    public void setIin(String iin) {
        if (!Validators.isValidIin(iin)) {
            throw new IllegalArgumentException(I18n.get("err.person.iin"));
        }
        this.iin = iin;
    }

    public LocalDate getBirthDate() { return birthDate; }

    public void setBirthDate(LocalDate birthDate) {
        if (birthDate != null && birthDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(I18n.get("err.person.birthDate"));
        }
        this.birthDate = birthDate;
    }

    public String getEmail() { return email; }

    public void setEmail(String email) {
        if (!Validators.isBlank(email) && !Validators.isValidEmail(email)) {
            throw new IllegalArgumentException(I18n.get("err.person.email"));
        }
        this.email = Validators.isBlank(email) ? null : email.trim();
    }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = Validators.isBlank(phone) ? null : phone.trim(); }
}
