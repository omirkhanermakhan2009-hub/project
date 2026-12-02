package kz.ums;

import kz.ums.database.DatabaseManager;
import kz.ums.repository.CourseReadRepository;
import kz.ums.repository.GradeRepository;
import kz.ums.repository.GradeScaleRepository;
import kz.ums.repository.GroupReadRepository;
import kz.ums.repository.SemesterReadRepository;
import kz.ums.repository.StudentRepository;
import kz.ums.repository.TeacherRepository;
import kz.ums.repository.UserRepository;
import kz.ums.service.AuthService;
import kz.ums.service.GpaCalculator;
import kz.ums.service.GradeCalculator;
import kz.ums.service.GradeService;
import kz.ums.service.StudentService;
import kz.ums.service.TeacherService;
import kz.ums.util.AppConfig;
import kz.ums.util.PasswordHasher;
import kz.ums.util.Pbkdf2PasswordHasher;

/**
 * Собирает приложение: кто кого использует. Контроллеры берут готовые сервисы отсюда
 * и не создают репозитории сами, а о SQL вообще ничего не знают.
 */
public final class AppContext {

    private static AppContext instance;

    public final DatabaseManager db;
    public final PasswordHasher hasher;
    public final AuthService auth;
    public final StudentService students;
    public final TeacherService teachers;
    public final GradeService grades;
    public final CourseReadRepository courses;
    public final GroupReadRepository groups;
    public final SemesterReadRepository semesters;

    private AppContext(DatabaseManager db, PasswordHasher hasher) {
        this.db = db;
        this.hasher = hasher;
        this.courses = new CourseReadRepository(db);
        this.groups = new GroupReadRepository(db);
        this.semesters = new SemesterReadRepository(db);

        GradeCalculator gradeCalculator = GradeCalculator.fromConfig(AppConfig.load(),
                new GradeScaleRepository(db).findAll());
        this.grades = new GradeService(new GradeRepository(db), courses, semesters,
                gradeCalculator, new GpaCalculator(gradeCalculator));
        this.students = new StudentService(new StudentRepository(db), grades);
        this.teachers = new TeacherService(new TeacherRepository(db));
        this.auth = new AuthService(new UserRepository(db, hasher), hasher);
    }

    public static void init(DatabaseManager db) {
        instance = new AppContext(db, new Pbkdf2PasswordHasher());
    }

    public static AppContext get() {
        if (instance == null) {
            throw new IllegalStateException("AppContext.init(db) не вызван");
        }
        return instance;
    }
}
