package kz.ums.service;

import kz.ums.exception.UmsException;
import kz.ums.exception.ValidationException;
import kz.ums.interfaces.TeacherProvider;
import kz.ums.model.Permission;
import kz.ums.model.Teacher;
import kz.ums.repository.TeacherRepository;
import kz.ums.util.I18n;
import kz.ums.util.Validators;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Бизнес-правила для преподавателей. Изменять может только тот, у кого MANAGE_TEACHERS (ADMIN).
 * Читать список и карточку может любой вошедший: имена преподавателей нужны в расписании всем ролям.
 */
public class TeacherService implements TeacherProvider {

    private final TeacherRepository teachers;

    public TeacherService(TeacherRepository teachers) {
        this.teachers = teachers;
    }

    public Teacher create(Teacher teacher) throws UmsException {
        AccessPolicy.require(Permission.MANAGE_TEACHERS);
        validate(teacher);
        return teachers.save(teacher);   // повторный ИИН даст DuplicateIinException
    }

    public void update(Teacher teacher) throws UmsException {
        AccessPolicy.require(Permission.MANAGE_TEACHERS);
        validate(teacher);
        teachers.update(teacher);
    }

    public void delete(Long id) {
        AccessPolicy.require(Permission.MANAGE_TEACHERS);
        teachers.delete(id);
    }

    @Override
    public List<Teacher> findAll() {
        return teachers.findAll();
    }

    @Override
    public Optional<Teacher> findById(Long id) {
        return teachers.findById(id);
    }

    /** Поиск по части ФИО или кафедры, без учёта регистра. */
    public List<Teacher> search(String query) {
        if (Validators.isBlank(query)) {
            return teachers.findAll();
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        return teachers.findAll().stream()
                .filter(t -> (t.getLastName() + " " + t.getFirstName() + " " + t.getMiddleName() + " " + t.getDepartment())
                        .toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    private void validate(Teacher t) throws ValidationException {
        if (t.getIin() == null) {
            throw new ValidationException(I18n.get("err.teacher.iin"));
        }
        if (Validators.isBlank(t.getDepartment())) {
            throw new ValidationException(I18n.get("err.teacher.department"));
        }
    }
}
