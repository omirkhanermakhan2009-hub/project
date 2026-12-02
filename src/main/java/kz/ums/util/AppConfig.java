package kz.ums.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Читает config.properties: сначала файл рядом с программой (его можно править), иначе встроенный в программу. */
public final class AppConfig {

    private AppConfig() {
    }

    public static Properties load() {
        Properties props = new Properties();
        Path external = Path.of("config.properties");
        try {
            if (Files.exists(external)) {
                try (InputStream in = Files.newInputStream(external)) {
                    props.load(in);
                }
            } else {
                try (InputStream in = AppConfig.class.getResourceAsStream("/config.properties")) {
                    if (in != null) {
                        props.load(in);
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать config.properties", e);
        }
        return props;
    }
}
