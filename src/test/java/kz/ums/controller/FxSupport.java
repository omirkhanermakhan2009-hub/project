package kz.ums.controller;

import javafx.application.Platform;

import java.awt.GraphicsEnvironment;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Один на все тесты ответ на вопрос «можно ли запустить JavaFX».
 *
 * Зачем отдельный класс: на сервере без экрана (GitHub Actions) первая попытка Platform.startup()
 * падает, а вторая попытка в той же JVM зависает навсегда. Когда каждый тест экранов запускал JavaFX сам,
 * первый тест правильно пропускался, а второй вешал весь прогон до лимита в 6 часов.
 * Здесь запуск пробуется не больше одного раза, а без экрана не пробуется вовсе.
 */
public final class FxSupport {

    private static Boolean available;

    private FxSupport() {
    }

    public static synchronized boolean isAvailable() {
        if (available == null) {
            available = tryStart();
        }
        return available;
    }

    private static boolean tryStart() {
        if (noDisplay()) {
            return false;
        }
        try {
            CountDownLatch started = new CountDownLatch(1);
            Platform.startup(started::countDown);
            return started.await(10, TimeUnit.SECONDS);
        } catch (IllegalStateException alreadyStarted) {
            return true;    // JavaFX уже запущен в этой JVM
        } catch (Throwable noDisplay) {
            return false;
        }
    }

    /** Нет экрана: явно включён headless-режим или Linux без DISPLAY и WAYLAND_DISPLAY (как на сервере CI). */
    private static boolean noDisplay() {
        if (GraphicsEnvironment.isHeadless() || Boolean.getBoolean("ums.headless")) {
            return true;
        }
        boolean linux = System.getProperty("os.name", "").toLowerCase().contains("linux");
        return linux && isBlank(System.getenv("DISPLAY")) && isBlank(System.getenv("WAYLAND_DISPLAY"));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
