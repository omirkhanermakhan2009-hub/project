package kz.ums.model;

import java.math.BigDecimal;

/** Строка шкалы оценок: диапазон баллов, буква и баллы GPA (например 95–100, «A», 4.00). */
public record ScaleEntry(int minScore, int maxScore, String letter, BigDecimal points) {
}
