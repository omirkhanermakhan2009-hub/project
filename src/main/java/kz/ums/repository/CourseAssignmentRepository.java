package kz.ums.repository;

import kz.ums.database.DatabaseManager;
import kz.ums.exception.DataAccessException;
import kz.ums.exception.UmsException;
import kz.ums.model.CourseAssignment;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Учебная нагрузка (таблица course_assignments). Как и в LessonRepository, курс, группа и
 * семестр читаются одним SELECT с JOIN, колонки переименованы приставками c_, g_, s_.
 */
public class CourseAssignmentRepository extends AbstractJdbcRepository<CourseAssignment> {

    private static final String SELECT = "SELECT a.id, a.teacher_id, a.lecture_pairs, a.practice_pairs, a.lab_pairs,"
            + " c.id AS c_id, c.code AS c_code, c.name_kk AS c_name_kk, c.name_ru AS c_name_ru,"
            + " c.credits AS c_credits, c.lecture_hours AS c_lecture_hours,"
            + " c.practice_hours AS c_practice_hours, c.lab_hours AS c_lab_hours, c.department AS c_department,"
            + " g.id AS g_id, g.code AS g_code, g.specialty AS g_specialty,"
            + " g.admission_year AS g_admission_year, g.curator_id AS g_curator_id,"
            + " s.id AS s_id, s.academic_year AS s_academic_year, s.number AS s_number,"
            + " s.start_date AS s_start_date, s.end_date AS s_end_date, s.is_current AS s_is_current"
            + " FROM course_assignments a"
            + " JOIN courses c ON c.id = a.course_id"
            + " JOIN student_groups g ON g.id = a.group_id"
            + " JOIN semesters s ON s.id = a.semester_id";

    private static final String ORDER = " ORDER BY c.code, g.code";

    public CourseAssignmentRepository(DatabaseManager db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "course_assignments";
    }

    @Override
    public Optional<CourseAssignment> findById(Long id) {
        return queryOne(SELECT + " WHERE a.id = ?", ps -> ps.setLong(1, id));
    }

    @Override
    public List<CourseAssignment> findAll() {
        return query(SELECT + ORDER, ps -> { });
    }

    public List<CourseAssignment> findBySemester(Long semesterId) {
        return query(SELECT + " WHERE a.semester_id = ?" + ORDER, ps -> ps.setLong(1, semesterId));
    }

    /** Нагрузка преподавателя за семестр. */
    public List<CourseAssignment> findByTeacher(Long teacherId, Long semesterId) {
        return query(SELECT + " WHERE a.teacher_id = ? AND a.semester_id = ?" + ORDER, ps -> {
            ps.setLong(1, teacherId);
            ps.setLong(2, semesterId);
        });
    }

    /** Вся нагрузка преподавателя за все семестры (чтобы понять, какие группы и курсы «его»). */
    public List<CourseAssignment> findByTeacher(Long teacherId) {
        return query(SELECT + " WHERE a.teacher_id = ?" + ORDER, ps -> ps.setLong(1, teacherId));
    }

    @Override
    public CourseAssignment save(CourseAssignment a) throws UmsException {
        requireSavedParts(a);
        try {
            a.setId(insert("INSERT INTO course_assignments (course_id, group_id, teacher_id, semester_id,"
                    + " lecture_pairs, practice_pairs, lab_pairs) VALUES (?,?,?,?,?,?,?)", ps -> bind(ps, a)));
            return a;
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    @Override
    public void update(CourseAssignment a) throws UmsException {
        requireSavedParts(a);
        try {
            execute("UPDATE course_assignments SET course_id=?, group_id=?, teacher_id=?, semester_id=?,"
                    + " lecture_pairs=?, practice_pairs=?, lab_pairs=? WHERE id=?", ps -> {
                bind(ps, a);
                ps.setLong(8, a.getId());
            });
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    @Override
    protected CourseAssignment map(ResultSet rs) throws SQLException {
        CourseAssignment a = new CourseAssignment(
                CourseRepository.map(rs, "c_"),
                GroupRepository.map(rs, "g_"),
                rs.getLong("teacher_id"),
                SemesterRepository.map(rs, "s_"),
                rs.getInt("lecture_pairs"),
                rs.getInt("practice_pairs"),
                rs.getInt("lab_pairs"));
        a.setId(rs.getLong("id"));
        return a;
    }

    private static void bind(PreparedStatement ps, CourseAssignment a) throws SQLException {
        ps.setLong(1, a.getCourse().getId());
        ps.setLong(2, a.getGroup().getId());
        ps.setLong(3, a.getTeacherId());
        ps.setLong(4, a.getSemester().getId());
        ps.setInt(5, a.getLecturePairs());
        ps.setInt(6, a.getPracticePairs());
        ps.setInt(7, a.getLabPairs());
    }

    private static void requireSavedParts(CourseAssignment a) {
        if (a.getCourse().getId() == null || a.getGroup().getId() == null || a.getSemester().getId() == null) {
            throw new IllegalArgumentException("Курс, группа и семестр должны быть сохранены в базе");
        }
    }

    /** UNIQUE (course_id, group_id, semester_id): у курса в группе за семестр одна запись нагрузки. */
    private UmsException translate(SQLException e) {
        if (isUniqueViolation(e, "course_assignments.course_id")) {
            return new UmsException("Этот курс уже назначен группе в этом семестре");
        }
        throw new DataAccessException("Не удалось сохранить нагрузку", e);
    }
}
