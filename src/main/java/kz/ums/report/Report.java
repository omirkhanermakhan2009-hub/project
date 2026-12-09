package kz.ums.report;

import kz.ums.exception.ReportExportException;
import kz.ums.interfaces.Exportable;
import kz.ums.model.Person;
import kz.ums.model.Course;
import kz.ums.util.CsvExporter;
import kz.ums.util.I18n;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Общая часть всех отчётов. Шаблонный метод generate() задаёт порядок работы один раз:
 * собрать строки (rows — у каждого отчёта своя), запомнить время, сложить всё в ReportResult.
 * Наследник пишет только headers(), rows() и, если нужно, footer() и chartData().
 * Выгрузка в CSV и TXT одна на всех — поэтому она здесь, а не в каждом отчёте.
 */
public abstract class Report implements Exportable {

    /** Значение, которого нет (например, экзамен ещё не сдан). */
    public static final String NO_VALUE = "—";

    /** Итог, с которого курс считается сданным (ниже — F). */
    public static final BigDecimal PASS_TOTAL = BigDecimal.valueOf(50);

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final String title;
    private LocalDateTime generatedAt;
    private ReportResult result;

    protected Report(String title) {
        this.title = title;
    }

    /** Названия колонок. */
    public abstract List<String> headers();

    /** Строки таблицы. Здесь отчёт собирает свои данные. */
    protected abstract List<List<String>> rows();

    /** Строки под таблицей (итоги). По умолчанию их нет. */
    protected List<String> footer() {
        return List.of();
    }

    /** Данные для BarChart на экране: подпись → число. Есть не у всех отчётов. */
    public Map<String, Number> chartData() {
        return Map.of();
    }

    /** Шаблонный метод: порядок одинаковый для всех отчётов, поэтому final. */
    public final ReportResult generate() {
        List<List<String>> rows = rows();
        generatedAt = LocalDateTime.now().withNano(0);
        result = new ReportResult(title, generatedAt, headers(), rows, footer());
        return result;
    }

    /** Последний результат; если отчёт ещё не формировали — формирует. */
    public ReportResult getResult() {
        return result != null ? result : generate();
    }

    public String getTitle() {
        return title;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    // ---------- выгрузка ----------

    /** CSV для Excel: UTF-8 с BOM и «;» — через CsvExporter лидера, поэтому кириллица не ломается. */
    @Override
    public void exportCsv(Path file) throws ReportExportException {
        ReportResult r = getResult();
        List<String[]> lines = new ArrayList<>();
        lines.add(new String[] {r.title()});
        lines.add(new String[] {I18n.get("report.generated"), TIME.format(r.generatedAt())});
        lines.add(r.headers().toArray(new String[0]));
        for (List<String> row : r.rows()) {
            lines.add(row.toArray(new String[0]));
        }
        for (String line : r.footer()) {
            lines.add(new String[] {line});
        }
        try {
            CsvExporter.write(file, lines);
        } catch (IOException e) {
            throw new ReportExportException(file, e);
        }
    }

    /** TXT для печати: колонки выровнены пробелами по самой длинной ячейке. */
    @Override
    public void exportTxt(Path file) throws ReportExportException {
        try {
            Files.writeString(file, toText(getResult()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ReportExportException(file, e);
        }
    }

    static String toText(ReportResult r) {
        int[] width = new int[r.headers().size()];
        for (int i = 0; i < width.length; i++) {
            width[i] = r.headers().get(i).length();
            for (List<String> row : r.rows()) {
                width[i] = Math.max(width[i], row.get(i).length());
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append(r.title()).append(System.lineSeparator());
        sb.append(I18n.get("report.generated")).append(": ").append(TIME.format(r.generatedAt())).append(System.lineSeparator());
        sb.append(System.lineSeparator());
        appendLine(sb, r.headers(), width);
        int total = 0;
        for (int w : width) {
            total += w + 2;
        }
        sb.append("-".repeat(Math.max(0, total - 2))).append(System.lineSeparator());
        for (List<String> row : r.rows()) {
            appendLine(sb, row, width);
        }
        if (r.isEmpty()) {
            sb.append(I18n.get("common.empty")).append(System.lineSeparator());
        }
        if (!r.footer().isEmpty()) {
            sb.append(System.lineSeparator());
            for (String line : r.footer()) {
                sb.append(line).append(System.lineSeparator());
            }
        }
        return sb.toString();
    }

    private static void appendLine(StringBuilder sb, List<String> cells, int[] width) {
        for (int i = 0; i < cells.size(); i++) {
            String cell = cells.get(i);
            sb.append(cell);
            if (i < cells.size() - 1) {
                sb.append(" ".repeat(width[i] - cell.length() + 2));
            }
        }
        sb.append(System.lineSeparator());
    }

    // ---------- для наследников ----------

    /** Число с двумя знаками («85.50») или «—», если значения нет. */
    protected static String format(BigDecimal value) {
        return value == null ? NO_VALUE : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    protected static String format(Integer value) {
        return value == null ? NO_VALUE : value.toString();
    }

    /** «Фамилия Имя Отчество». */
    /** Название курса на языке интерфейса: казахское при ҚАЗ, иначе русское. */
    protected static String courseName(Course c) {
        return I18n.isKazakh() ? c.getNameKk() : c.getNameRu();
    }

    protected static String fullName(Person p) {
        String name = p.getLastName() + " " + p.getFirstName();
        return p.getMiddleName() == null ? name : name + " " + p.getMiddleName();
    }

    /** Сравнение по ФИО с правилами русского алфавита (Collator), а не по кодам символов. */
    protected static final Comparator<Person> BY_NAME = Comparator.comparing(Report::fullName,
            Collator.getInstance(Locale.forLanguageTag("ru")));
}
