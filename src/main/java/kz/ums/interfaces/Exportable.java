package kz.ums.interfaces;

import kz.ums.exception.ReportExportException;

import java.nio.file.Path;

/** Что можно выгрузить в файл. Отчёты выгружаются в CSV (для Excel) и в TXT (для печати). */
public interface Exportable {

    void exportCsv(Path file) throws ReportExportException;

    void exportTxt(Path file) throws ReportExportException;
}
