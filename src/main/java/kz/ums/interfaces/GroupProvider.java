package kz.ums.interfaces;

import kz.ums.model.StudentGroup;

import java.util.List;
import java.util.Optional;

/** Контракт модуля групп. */
public interface GroupProvider {

    List<StudentGroup> findAll();

    Optional<StudentGroup> findById(Long id);
}
