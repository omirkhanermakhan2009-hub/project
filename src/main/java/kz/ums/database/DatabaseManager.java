package kz.ums.database;

import kz.ums.exception.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Выдаёт соединения с базой и создаёт таблицы.
 * Конструктор приватный (инкапсуляция): объект создаётся только фабричными методами
 * fromConfig() и forUrl(), поэтому URL нельзя забыть или подменить после создания.
 */
public final class DatabaseManager {

    /** Файлы схем выполняются строго по порядку: студент ссылается на группу, занятие — на преподавателя. */
    private static final String[] SCHEMA_FILES = {
            "schema/01_reference.sql",
            "schema/02_people.sql",
            "schema/03_lessons.sql"
    };

    private final String url;

    private DatabaseManager(String url) {
        this.url = url;
    }

    /** URL берётся из ./config.properties рядом с программой, а если файла нет — из ресурсов. */
    public static DatabaseManager fromConfig() {
        Properties props = new Properties();
        Path external = Path.of("config.properties");
        try {
            if (Files.exists(external)) {
                try (InputStream in = Files.newInputStream(external)) {
                    props.load(in);
                }
            } else {
                try (InputStream in = DatabaseManager.class.getResourceAsStream("/config.properties")) {
                    if (in != null) {
                        props.load(in);
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать config.properties", e);
        }
        return new DatabaseManager(props.getProperty("db.url", "jdbc:sqlite:ums.db"));
    }

    public static DatabaseManager forUrl(String url) {
        return new DatabaseManager(url);
    }

    /** Новое соединение. Закрывает его вызывающий код через try-with-resources. */
    public Connection getConnection() {
        try {
            Connection connection = DriverManager.getConnection(url);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            registerLowerFunction(connection);
            return connection;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось подключиться к базе: " + url, e);
        }
    }

    /**
     * Встроенные lower() и LIKE в SQLite понимают регистр только у латиницы, а у кириллицы — нет.
     * Поэтому добавляем свою SQL-функцию ulower(текст): она переводит в нижний регистр средствами Java.
     */
    private static void registerLowerFunction(Connection connection) throws SQLException {
        org.sqlite.Function.create(connection, "ulower", new org.sqlite.Function() {
            @Override
            protected void xFunc() throws SQLException {
                String value = value_text(0);
                result(value == null ? null : value.toLowerCase(java.util.Locale.ROOT));
            }
        });
    }

    /** Выполняет файлы схем по порядку. Если файла ещё нет — пропускает. */
    public void initSchema() {
        try (Connection connection = getConnection(); Statement st = connection.createStatement()) {
            for (String file : SCHEMA_FILES) {
                String sql = readResource(file);
                if (sql == null) {
                    continue;
                }
                for (String statement : splitStatements(sql)) {
                    st.execute(statement);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось создать таблицы", e);
        }
    }

    private static String readResource(String path) {
        try (InputStream in = DatabaseManager.class.getResourceAsStream("/" + path)) {
            if (in == null) {
                return null;
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать " + path, e);
        }
    }

    /** Режет скрипт по «;» и убирает строки-комментарии «--». Триггеры в схемах не используем. */
    static String[] splitStatements(String script) {
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }
        return java.util.Arrays.stream(cleaned.toString().split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
    }
}
