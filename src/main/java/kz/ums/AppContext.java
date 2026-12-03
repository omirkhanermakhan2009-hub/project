package kz.ums;

import kz.ums.database.DatabaseManager;
import kz.ums.repository.CourseAssignmentRepository;
import kz.ums.repository.CourseRepository;
import kz.ums.repository.GradeRepository;
import kz.ums.repository.GradeScaleRepository;
import kz.ums.repository.GroupRepository;
import kz.ums.repository.LessonRepository;
import kz.ums.repository.RoomRepository;
import kz.ums.repository.SemesterRepository;
import kz.ums.repository.StudentRepository;
import kz.ums.repository.TimeSlotRepository;
import kz.ums.repository.TeacherRepository;
import kz.ums.repository.UserRepository;
import kz.ums.service.AuthService;
import kz.ums.service.ConflictChecker;
import kz.ums.service.CourseService;
import kz.ums.service.ReportService;
import kz.ums.service.ScheduleService;
import kz.ums.service.GroupService;
import kz.ums.service.RoomService;
import kz.ums.service.SemesterService;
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
    // модуль друга: справочники и расписание
    public final CourseService courses;
    public final GroupService groups;
    public final SemesterService semesters;
    public final RoomService rooms;
    public final TimeSlotRepository timeSlots;
    public final ScheduleService schedule;
    public final ReportService reports;

    private AppContext(DatabaseManager db, PasswordHasher hasher) {
        this.db = db;
        this.hasher = hasher;
        this.teachers = new TeacherService(new TeacherRepository(db));
        this.courses = new CourseService(new CourseRepository(db));
        this.groups = new GroupService(new GroupRepository(db), teachers);
        this.semesters = new SemesterService(new SemesterRepository(db));
        this.rooms = new RoomService(new RoomRepository(db));

        GradeCalculator gradeCalculator = GradeCalculator.fromConfig(AppConfig.load(),
                new GradeScaleRepository(db).findAll());
        this.grades = new GradeService(new GradeRepository(db), courses, semesters,
                gradeCalculator, new GpaCalculator(gradeCalculator));
        this.students = new StudentService(new StudentRepository(db), grades);
        this.timeSlots = new TimeSlotRepository(db);
        this.schedule = new ScheduleService(new LessonRepository(db), new ConflictChecker(students), students);
        this.reports = new ReportService(grades, grades::evaluate, students, teachers, courses, groups, semesters,
                new CourseAssignmentRepository(db));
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
