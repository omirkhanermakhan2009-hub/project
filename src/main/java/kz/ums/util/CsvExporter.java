package kz.ums.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Запись CSV для Excel: UTF-8 с BOM (чтобы кириллица и казахские буквы не ломались), разделитель «;». */
public final class CsvExporter {

    private CsvExporter() {
    }

    public static void write(Path file, List<String[]> rows) throws IOException {
        StringBuilder sb = new StringBuilder("﻿");
        for (String[] row : rows) {
            for (int i = 0; i < row.length; i++) {
                if (i > 0) {
                    sb.append(';');
                }
                sb.append(escape(row[i]));
            }
            sb.append("\r\n");
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
