package kz.ums.util;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/** Тексты интерфейса на русском и казахском: из файлов i18n/messages_ru.properties и messages_kk.properties. */
public final class I18n {

    private static final String BUNDLE = "i18n.messages";
    private static final ResourceBundle.Control NO_FALLBACK =
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private static Locale locale = Locale.forLanguageTag("ru");
    private static ResourceBundle bundle = load();

    private I18n() {
    }

    private static ResourceBundle load() {
        return ResourceBundle.getBundle(BUNDLE, locale, NO_FALLBACK);
    }

    public static void setLanguage(String languageTag) {
        locale = Locale.forLanguageTag(languageTag);
        bundle = load();
    }

    public static boolean isKazakh() {
        return "kk".equals(locale.getLanguage());
    }

    /** Нужен загрузчику FXML: подставляет значения вместо «%ключ» в файлах экранов. */
    public static ResourceBundle bundle() {
        return bundle;
    }

    public static String get(String key) {
        return bundle.containsKey(key) ? bundle.getString(key) : "!" + key + "!";
    }

    public static String format(String key, Object... args) {
        return MessageFormat.format(get(key), args);
    }
}
