package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.UmsException;
import kz.ums.model.Lesson;
import kz.ums.model.LessonType;
import kz.ums.model.WeekParity;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Занятия. В таблице lessons только id связанных записей, а объекту Lesson нужны целые
 * Course, StudentGroup, Room, TimeSlot и Semester. Поэтому чтение — один SELECT с JOIN:
 * все данные приходят одной строкой, без отдельного запроса на каждый курс и аудиторию.
 * Колонки связанных таблиц переименованы с приставками (c_, g_, r_, t_, s_), иначе
 * id, code, number и type разных таблиц совпали бы по имени.
 */
public class LessonRepository extends AbstractJdbcRepository<Lesson> {

    private static final String SELECT = "SELECT l.id, l.type, l.teacher_id, l.week_parity,"
            + " c.id AS c_id, c.code AS c_code, c.name_kk AS c_name_kk, c.name_ru AS c_name_ru,"
            + " c.credits AS c_credits, c.lecture_hours AS c_lecture_hours,"
            + " c.practice_hours AS c_practice_hours, c.lab_hours AS c_lab_hours, c.department AS c_department,"
            + " g.id AS g_id, g.code AS g_code, g.specialty AS g_specialty,"
            + " g.admission_year AS g_admission_year, g.curator_id AS g_curator_id,"
            + " r.id AS r_id, r.number AS r_number, r.building AS r_building, r.capacity AS r_capacity,"
            + " r.type AS r_type, r.equipment AS r_equipment,"
            + " t.id AS t_id, t.day_of_week AS t_day_of_week, t.pair_number AS t_pair_number,"
            + " t.start_time AS t_start_time, t.end_time AS t_end_time,"
            + " s.id AS s_id, s.academic_year AS s_academic_year, s.number AS s_number,"
            + " s.start_date AS s_start_date, s.end_date AS s_end_date, s.is_current AS s_is_current"
            + " FROM lessons l"
            + " JOIN courses c ON c.id = l.course_id"
            + " JOIN student_groups g ON g.id = l.group_id"
            + " JOIN rooms r ON r.id = l.room_id"
            + " JOIN time_slots t ON t.id = l.time_slot_id"
            + " JOIN semesters s ON s.id = l.semester_id";

    /** Порядок как в сетке: по дню, потом по паре. */
    private static final String ORDER = " ORDER BY t.day_of_week, t.pair_number, l.id";

    public LessonRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "lessons";
    }

    // findById и findAll родителя делают SELECT * без JOIN — заменяем своими

    @Override
    public Optional<Lesson> findById(Long id) {
        return queryOne(SELECT + " WHERE l.id = ?", ps -> ps.setLong(1, id));
    }

    @Override
    public List<Lesson> findAll() {
        return query(SELECT + ORDER, ps -> { });
    }

    public List<Lesson> findBySemester(Long semesterId) {
        return query(SELECT + " WHERE l.semester_id = ?" + ORDER, ps -> ps.setLong(1, semesterId));
    }

    /** Расписание группы на семестр. */
    public List<Lesson> findByGroup(Long groupId, Long semesterId) {
        return query(SELECT + " WHERE l.group_id = ? AND l.semester_id = ?" + ORDER, ps -> {
            ps.setLong(1, groupId);
            ps.setLong(2, semesterId);
        });
    }

    /** Расписание преподавателя на семестр. */
    public List<Lesson> findByTeacher(Long teacherId, Long semesterId) {
        return query(SELECT + " WHERE l.teacher_id = ? AND l.semester_id = ?" + ORDER, ps -> {
            ps.setLong(1, teacherId);
            ps.setLong(2, semesterId);
        });
    }

    /** Занятость аудитории на семестр. */
    public List<Lesson> findByRoom(Long roomId, Long semesterId) {
        return query(SELECT + " WHERE l.room_id = ? AND l.semester_id = ?" + ORDER, ps -> {
            ps.setLong(1, roomId);
            ps.setLong(2, semesterId);
        });
    }

    /**
     * Сохраняет занятие. Курс, группа, аудитория, слот и семестр уже должны быть в базе (иметь id).
     * UmsException — если тот же слот с той же чётностью уже занят (страховка UNIQUE из 03_lessons.sql).
     */
    @Override
    public Lesson save(Lesson lesson) throws UmsException {
        requireSavedParts(lesson);
        try {
            lesson.setId(insert("INSERT INTO lessons (type, course_id, teacher_id, group_id, room_id, time_slot_id,"
                    + " week_parity, semester_id) VALUES (?,?,?,?,?,?,?,?)", ps -> bind(ps, lesson)));
            return lesson;
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    @Override
    public void update(Lesson lesson) throws UmsException {
        requireSavedParts(lesson);
        try {
            execute("UPDATE lessons SET type=?, course_id=?, teacher_id=?, group_id=?, room_id=?, time_slot_id=?,"
                    + " week_parity=?, semester_id=? WHERE id=?", ps -> {
                bind(ps, lesson);
                ps.setLong(9, lesson.getId());
            });
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /**
     * Строка JOIN-запроса → нужный подкласс Lesson. Какой именно — решает колонка type
     * через фабрику Lesson.create (полиморфная сборка без рефлексии).
     */
    @Override
    protected Lesson map(ResultSet rs) throws SQLException {
        Lesson lesson = Lesson.create(
                LessonType.valueOf(rs.getString("type")),
                CourseRepository.map(rs, "c_"),
                rs.getLong("teacher_id"),
                GroupRepository.map(rs, "g_"),
                RoomRepository.map(rs, "r_"),
                TimeSlotRepository.map(rs, "t_"),
                WeekParity.valueOf(rs.getString("week_parity")),
                SemesterRepository.map(rs, "s_"));
        lesson.setId(rs.getLong("id"));
        return lesson;
    }

    private static void bind(PreparedStatement ps, Lesson l) throws SQLException {
        ps.setString(1, l.getType().name());
        ps.setLong(2, l.getCourse().getId());
        ps.setLong(3, l.getTeacherId());
        ps.setLong(4, l.getGroup().getId());
        ps.setLong(5, l.getRoom().getId());
        ps.setLong(6, l.getTimeSlot().getId());
        ps.setString(7, l.getWeekParity().name());
        ps.setLong(8, l.getSemester().getId());
    }

    private static void requireSavedParts(Lesson l) {
        if (l.getCourse().getId() == null || l.getGroup().getId() == null || l.getRoom().getId() == null
                || l.getTimeSlot().getId() == null || l.getSemester().getId() == null) {
            throw new IllegalArgumentException("Курс, группа, аудитория, слот и семестр должны быть сохранены в базе");
        }
    }

    /** UNIQUE → понятное UmsException; остальное (например, нет такого преподавателя) — DataAccessException. */
    private UmsException translate(SQLException e) {
        if (isUniqueViolation(e, "lessons.room_id")) {
            return new UmsException("Аудитория уже занята в этом слоте");
        }
        if (isUniqueViolation(e, "lessons.teacher_id")) {
            return new UmsException("Преподаватель уже занят в этом слоте");
        }
        if (isUniqueViolation(e, "lessons.group_id")) {
            return new UmsException("У группы уже есть занятие в этом слоте");
        }
        throw new DataAccessException("Не удалось сохранить занятие", e);
    }
}
