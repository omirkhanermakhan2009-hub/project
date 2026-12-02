package kz.ums.interfaces;

import kz.ums.model.Student;

import java.util.List;
import java.util.Optional;

/** Контракт модуля студентов. Модуль расписания и отчётов зависит от него, а не от класса StudentService. */
public interface StudentProvider {

    List<Student> findAll();

    Optional<Student> findById(Long id);

    List<Student> findByGroup(Long groupId);

    void assignToGroup(Long studentId, Long groupId);
}
