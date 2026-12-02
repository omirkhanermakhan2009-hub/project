package kz.ums.interfaces;

import kz.ums.model.Grade;

import java.math.BigDecimal;
import java.util.List;

/** Контракт модуля оценок. Отчёты берут оценки и GPA только через него, формулу GPA не дублируют. */
public interface GradeProvider {

    List<Grade> findByStudent(Long studentId);

    List<Grade> findByCourseAndSemester(Long courseId, Long semesterId);

    /** Накопительный GPA студента (BigDecimal, 2 знака). */
    BigDecimal gpaOf(Long studentId);
}
