package kz.ums.util;

import kz.ums.exception.DuplicateIinException;
import kz.ums.exception.InvalidGradeException;
import kz.ums.model.Student;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nTest {

    @AfterEach
    void backToRussian() {
        I18n.setLanguage("ru");
    }

    private static Properties load(String lang) throws Exception {
        Properties p = new Properties();
        try (InputStream in = I18nTest.class.getResourceAsStream("/i18n/messages_" + lang + ".properties")) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    @Test
    void bothLanguagesHaveTheSameKeys() throws Exception {
        Set<String> onlyRu = new TreeSet<>(load("ru").stringPropertyNames());
        onlyRu.removeAll(load("kk").stringPropertyNames());
        Set<String> onlyKk = new TreeSet<>(load("kk").stringPropertyNames());
        onlyKk.removeAll(load("ru").stringPropertyNames());
        assertTrue(onlyRu.isEmpty(), "нет перевода на казахский: " + onlyRu);
        assertTrue(onlyKk.isEmpty(), "нет перевода на русский: " + onlyKk);
    }

    @Test
    void validationErrorsFollowSelectedLanguage() {
        I18n.setLanguage("kk");
        IllegalArgumentException kk = assertThrows(IllegalArgumentException.class,
                () -> new Student("Иванов", "Иван", null, "123", 1L));
        assertEquals("ЖСН дәл 12 цифрдан тұруы керек", kk.getMessage());

        I18n.setLanguage("ru");
        IllegalArgumentException ru = assertThrows(IllegalArgumentException.class,
                () -> new Student("Иванов", "Иван", null, "123", 1L));
        assertEquals("ИИН должен состоять ровно из 12 цифр", ru.getMessage());
    }

    @Test
    void exceptionMessagesAreFormattedWithoutNumberGrouping() {
        I18n.setLanguage("kk");
        assertEquals("ЖСН 050101500123 иесі жүйеде бұрыннан бар",
                new DuplicateIinException("050101500123").getMessage());
        String grade = new InvalidGradeException("Емтихан", 1000).getMessage();
        assertTrue(grade.contains("1000"), grade);        // а не «1 000»
        assertFalse(grade.contains("!err"), grade);       // ключ найден
    }
}
