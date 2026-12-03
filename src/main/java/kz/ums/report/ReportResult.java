package kz.ums.report;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Готовый отчёт: заголовок, время, названия колонок, строки и итоговые строки под таблицей.
 * Все значения уже строки — таблица на экране и файлы CSV/TXT показывают их как есть.
 * Списки неизменяемые (List.copyOf), поэтому результат можно спокойно отдавать экрану.
 */
public record ReportResult(String title, LocalDateTime generatedAt, List<String> headers,
                           List<List<String>> rows, List<String> footer) {

    public ReportResult {
        headers = List.copyOf(headers);
        rows = rows.stream().map(List::copyOf).toList();
        footer = List.copyOf(footer);
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }

    /** Тот же отчёт с другим порядком строк (для сортировки по колонке). */
    public ReportResult withRows(List<List<String>> newRows) {
        return new ReportResult(title, generatedAt, headers, newRows, footer);
    }
}
