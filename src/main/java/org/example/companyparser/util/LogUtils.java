package org.example.companyparser.util;

import java.util.logging.ConsoleHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Централизованная настройка логирования приложения.
 */
public final class LogUtils {

    private static volatile boolean configured;

    private LogUtils() {
    }

    public static Logger getLogger(Class<?> clazz) {
        configureIfNeeded();
        return Logger.getLogger(clazz.getName());
    }

    private static synchronized void configureIfNeeded() {
        if (configured) {
            return;
        }

        Logger rootLogger = Logger.getLogger("");
        for (Handler handler : rootLogger.getHandlers()) {
            rootLogger.removeHandler(handler);
        }

        ConsoleHandler consoleHandler = new ConsoleHandler();
        consoleHandler.setLevel(Level.INFO);
        consoleHandler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                return String.format(
                        "[%1$tF %1$tT] [%2$-7s] [%3$s] %4$s%n",
                        record.getMillis(),
                        record.getLevel().getName(),
                        record.getLoggerName(),
                        formatMessage(record)
                );
            }
        });

        rootLogger.addHandler(consoleHandler);
        rootLogger.setLevel(Level.INFO);
        configured = true;
    }
}
