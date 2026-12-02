package kz.ums.interfaces;

import kz.ums.model.Grade;

import java.math.BigDecimal;
import java.util.List;

/** То, у чего есть оценки и GPA. Сейчас его реализует Student. */
public interface Gradable {

    BigDecimal getGpa();

    List<Grade> getGrades();
}
