package kz.ums.service;

import kz.ums.exception.DuplicateCodeException;
import kz.ums.exception.EntityInUseException;
import kz.ums.interfaces.GroupProvider;
import kz.ums.interfaces.TeacherProvider;
import kz.ums.model.Permission;
import kz.ums.model.StudentGroup;
import kz.ums.repository.GroupRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Бизнес-правила групп. Реализует GroupProvider для модуля лидера.
 * Преподавателя-куратора проверяет через интерфейс TeacherProvider: класс TeacherService лидера мне знать не нужно.
 */
public class GroupService implements GroupProvider {

    public enum SortField { CODE, ADMISSION_YEAR }

    private final GroupRepository repository;
    private final TeacherProvider teachers;

    public GroupService(GroupRepository repository, TeacherProvider teachers) {
        this.repository = repository;
        this.teachers = teachers;
    }

    @Override
    public List<StudentGroup> findAll() {
        return repository.findAll();
    }

    @Override
    public Optional<StudentGroup> findById(Long id) {
        return repository.findById(id);
    }

    public Optional<StudentGroup> findByCode(String code) {
        return repository.findByCode(code);
    }

    public StudentGroup create(StudentGroup group) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (group.getId() != null) {
            throw new IllegalArgumentException("Группа уже сохранена, используйте update");
        }
        checkCurator(group);
        return repository.save(group);
    }

    public void update(StudentGroup group) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (group.getId() == null) {
            throw new IllegalArgumentException("Группа ещё не сохранена, используйте create");
        }
        checkCurator(group);
        repository.update(group);
    }

    /** Удалить можно только группу без студентов и без нагрузок. */
    public void delete(Long id) throws EntityInUseException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        int references = repository.countReferences(id);
        if (references > 0) {
            throw new EntityInUseException("Группа", references);
        }
        repository.delete(id);
    }

    /** Поиск по части кода группы или специальности. */
    public List<StudentGroup> search(String query) {
        List<StudentGroup> all = repository.findAll();
        if (query == null || query.isBlank()) {
            return all;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<StudentGroup> result = new ArrayList<>();
        for (StudentGroup g : all) {
            if (g.getCode().toLowerCase(Locale.ROOT).contains(q)
                    || g.getSpecialty().toLowerCase(Locale.ROOT).contains(q)) {
                result.add(g);
            }
        }
        return result;
    }

    public static List<StudentGroup> sort(List<StudentGroup> groups, SortField field, boolean ascending) {
        Comparator<StudentGroup> comparator = switch (field) {
            case CODE -> Comparator.comparing(StudentGroup::getCode);
            case ADMISSION_YEAR -> Comparator.comparingInt(StudentGroup::getAdmissionYear)
                    .thenComparing(StudentGroup::getCode);
        };
        if (!ascending) {
            comparator = comparator.reversed();
        }
        List<StudentGroup> result = new ArrayList<>(groups);
        result.sort(comparator);
        return result;
    }

    /**
     * В таблице student_groups нет внешнего ключа на teachers (она создаётся раньше),
     * поэтому существование куратора проверяется здесь.
     */
    private void checkCurator(StudentGroup group) {
        Long curatorId = group.getCuratorId();
        if (curatorId != null && teachers.findById(curatorId).isEmpty()) {
            throw new IllegalArgumentException("Преподаватель-куратор с id " + curatorId + " не найден");
        }
    }
}
