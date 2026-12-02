package kz.ums.service;

import java.util.List;

/** Итог импорта из CSV: сколько записано и какие строки отвергнуты (с номером и причиной). */
public record ImportResult(int imported, List<String> errors) {
}
