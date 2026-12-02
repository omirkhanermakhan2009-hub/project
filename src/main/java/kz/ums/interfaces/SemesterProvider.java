package kz.ums.interfaces;

import kz.ums.model.Semester;

import java.util.List;
import java.util.Optional;

/** Контракт модуля семестров. Выписка оценок группируется по семестрам и берёт их через этот интерфейс. */
public interface SemesterProvider {

    List<Semester> findAll();

    Optional<Semester> findById(Long id);
}
