package kz.ums.service;

import java.math.BigDecimal;

/**
 * Что получилось по одной оценке. Если экзамена ещё нет (complete == false), total, letter и points равны null.
 * admitted — допущен ли студент к экзамену по РК1 и РК2.
 */
public record GradeResult(BigDecimal total, String letter, BigDecimal points, boolean admitted, boolean complete) {
}
