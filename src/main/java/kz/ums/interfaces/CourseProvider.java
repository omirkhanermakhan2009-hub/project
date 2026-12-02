package kz.ums.interfaces;

import kz.ums.model.Course;

import java.util.List;
import java.util.Optional;

/** Контракт модуля курсов. */
public interface CourseProvider {

    List<Course> findAll();

    Optional<Course> findById(Long id);
}
