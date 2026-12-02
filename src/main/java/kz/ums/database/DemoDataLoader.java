package kz.ums.database;

import kz.ums.exception.UmsException;
import kz.ums.model.Role;
import kz.ums.model.Student;
import kz.ums.model.Teacher;
import kz.ums.model.User;
import kz.ums.repository.StudentRepository;
import kz.ums.repository.TeacherRepository;
import kz.ums.repository.UserRepository;
import kz.ums.util.PasswordHasher;
import kz.ums.util.Pbkdf2PasswordHasher;

/**
 * Создаёт демо-пользователей, если их ещё нет: admin, teacher1, student1.
 * Все данные вымышленные. Пароли для демонстрации перечислены в README.
 */
public class DemoDataLoader {

    private final UserRepository users;
    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final PasswordHasher hasher;

    public DemoDataLoader(DatabaseManager db, PasswordHasher hasher) {
        this.users = new UserRepository(db, hasher);
        this.teachers = new TeacherRepository(db);
        this.students = new StudentRepository(db);
        this.hasher = hasher;
    }

    public void load() throws UmsException {
        if (users.findByLogin("admin").isEmpty()) {
            addUser("admin", "admin12345", Role.ADMIN, null);
        }
        if (users.findByLogin("teacher1").isEmpty()) {
            Teacher t = new Teacher("Демо", "Преподаватель", null, "Информатика");
            t.setIin("900101000011");
            teachers.save(t);
            addUser("teacher1", "teacher12345", Role.TEACHER, t.getId());
        }
        if (users.findByLogin("student1").isEmpty()) {
            Student s = new Student("Демо", "Студент", null, "050101000022", null);
            students.save(s);
            addUser("student1", "student12345", Role.STUDENT, s.getId());
        }
    }

    private void addUser(String login, String password, Role role, Long personId) {
        String stored = hasher.hash(password);
        users.save(new User(login, stored, Pbkdf2PasswordHasher.saltOf(stored), role, personId, hasher));
    }
}
