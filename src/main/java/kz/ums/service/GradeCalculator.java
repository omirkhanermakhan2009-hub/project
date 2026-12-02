package kz.ums.service;

import kz.ums.model.Grade;
import kz.ums.model.ScaleEntry;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * Итоговый балл, буква и допуск к экзамену. Это единственное место, где считается итог по курсу.
 * Итог = вес1 · РК1 + вес2 · РК2 + вес3 · Экзамен, округление до 2 знаков (HALF_UP).
 */
public class GradeCalculator {

    private final BigDecimal weightRk1;
    private final BigDecimal weightRk2;
    private final BigDecimal weightExam;
    private final BigDecimal admissionThreshold;

    /** Ключ — нижняя граница диапазона, поэтому подходящую строку шкалы находит floorEntry. */
    private final TreeMap<Integer, ScaleEntry> scale = new TreeMap<>();

    public GradeCalculator(BigDecimal weightRk1, BigDecimal weightRk2, BigDecimal weightExam,
                           BigDecimal admissionThreshold, List<ScaleEntry> scaleEntries) {
        if (weightRk1.add(weightRk2).add(weightExam).compareTo(BigDecimal.ONE) != 0) {
            throw new IllegalArgumentException("Сумма весов оценок должна быть равна 1");
        }
        if (scaleEntries.isEmpty()) {
            throw new IllegalArgumentException("Шкала оценок пуста");
        }
        this.weightRk1 = weightRk1;
        this.weightRk2 = weightRk2;
        this.weightExam = weightExam;
        this.admissionThreshold = admissionThreshold;
        for (ScaleEntry entry : scaleEntries) {
            scale.put(entry.minScore(), entry);
        }
    }

    /** Веса и порог берутся из config.properties, а если там нет — используются значения по умолчанию. */
    public static GradeCalculator fromConfig(Properties config, List<ScaleEntry> scaleEntries) {
        return new GradeCalculator(
                new BigDecimal(config.getProperty("grade.weight.rk1", "0.3")),
                new BigDecimal(config.getProperty("grade.weight.rk2", "0.3")),
                new BigDecimal(config.getProperty("grade.weight.exam", "0.4")),
                new BigDecimal(config.getProperty("grade.admission.threshold", "50")),
                scaleEntries);
    }

    /** Итог по трём баллам или null, если чего-то не хватает. */
    public BigDecimal total(Grade g) {
        if (g.getRk1() == null || g.getRk2() == null || g.getExam() == null) {
            return null;
        }
        return weightRk1.multiply(BigDecimal.valueOf(g.getRk1()))
                .add(weightRk2.multiply(BigDecimal.valueOf(g.getRk2())))
                .add(weightExam.multiply(BigDecimal.valueOf(g.getExam())))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Строка шкалы для балла. Дробная часть отбрасывается (94.99 — это ещё A-, а не A),
     * поэтому подходит floorEntry по целой части.
     */
    public ScaleEntry scaleFor(BigDecimal total) {
        int whole = total.setScale(0, RoundingMode.FLOOR).intValue();
        Map.Entry<Integer, ScaleEntry> entry = scale.floorEntry(Math.max(whole, 0));
        return entry.getValue();
    }

    /**
     * Допуск к экзамену: средневзвешенное РК1 и РК2 (по их весам) в пересчёте на 100 баллов
     * не ниже порога. Если какого-то РК нет — не допущен. Формулу допуска нужно подтвердить у преподавателя.
     */
    public boolean isAdmitted(Grade g) {
        if (g.getRk1() == null || g.getRk2() == null) {
            return false;
        }
        BigDecimal weighted = weightRk1.multiply(BigDecimal.valueOf(g.getRk1()))
                .add(weightRk2.multiply(BigDecimal.valueOf(g.getRk2())));
        BigDecimal average = weighted.divide(weightRk1.add(weightRk2), 2, RoundingMode.HALF_UP);
        return average.compareTo(admissionThreshold) >= 0;
    }

    public GradeResult evaluate(Grade g) {
        boolean admitted = isAdmitted(g);
        BigDecimal total = total(g);
        if (total == null) {
            return new GradeResult(null, null, null, admitted, false);
        }
        ScaleEntry entry = scaleFor(total);
        return new GradeResult(total, entry.letter(), entry.points(), admitted, true);
    }
}
