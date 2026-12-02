package kz.ums.interfaces;

import kz.ums.model.Teacher;

import java.util.List;
import java.util.Optional;

/** Контракт модуля преподавателей. */
public interface TeacherProvider {

    List<Teacher> findAll();

    Optional<Teacher> findById(Long id);
}
