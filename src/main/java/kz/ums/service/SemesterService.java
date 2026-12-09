package kz.ums.service;

import kz.ums.exception.DuplicateCodeException;
import kz.ums.exception.EntityInUseException;
import kz.ums.interfaces.SemesterProvider;
import kz.ums.model.Permission;
import kz.ums.model.Semester;
import kz.ums.repository.SemesterRepository;

import java.util.List;
import java.util.Optional;

/**
 * Семестры. Правило: текущим может быть только один семестр.
 * Реализует SemesterProvider — через него семестры берёт модуль оценок лидера.
 */
public class SemesterService implements SemesterProvider {

    private final SemesterRepository repository;

    public SemesterService(SemesterRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Semester> findAll() {
        return repository.findAll();
    }

    @Override
    public Optional<Semester> findById(Long id) {
        return repository.findById(id);
    }

    public Optional<Semester> findCurrent() {
        return repository.findCurrent();
    }

    public Semester create(Semester semester) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (semester.getId() != null) {
            throw new IllegalArgumentException("Семестр уже сохранён, используйте update");
        }
        if (semester.isCurrent()) {
            repository.clearCurrent();
        }
        return repository.save(semester);
    }

    public void update(Semester semester) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (semester.getId() == null) {
            throw new IllegalArgumentException("Семестр ещё не сохранён, используйте create");
        }
        if (semester.isCurrent()) {
            repository.clearCurrent();
        }
        repository.update(semester);
    }

    /** Сделать семестр текущим; у прежнего текущего отметка снимается. */
    public void makeCurrent(Long id) throws DuplicateCodeException {
        Semester semester = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Семестр с id " + id + " не найден"));
        semester.setCurrent(true);
        update(semester);
    }

    public void delete(Long id) throws EntityInUseException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        int references = repository.countReferences(id);
        if (references > 0) {
            throw new EntityInUseException("semester", references);
        }
        repository.delete(id);
    }
}
