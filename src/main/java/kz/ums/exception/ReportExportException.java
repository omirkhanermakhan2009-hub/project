package kz.ums.exception;

import kz.ums.util.I18n;
import java.nio.file.Path;

/** Не удалось записать отчёт в файл: нет папки, нет прав на запись, файл открыт в Excel и т. п. */
public class ReportExportException extends UmsException {

    private final Path file;

    public ReportExportException(Path file, Throwable cause) {
        super(I18n.format("err.report.export", String.valueOf(file), cause.getMessage()), cause);
        this.file = file;
    }

    public Path getFile() {
        return file;
    }
}
