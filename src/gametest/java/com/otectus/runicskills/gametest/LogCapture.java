package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.config.Property;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Records what the mod logger writes at DEBUG and above while open.
 *
 * <p>It swaps in a logger configuration of its own and takes it out again. Adding and removing an
 * appender on the logger itself leaves an empty configuration behind, and every later INFO line of
 * the run is lost, including the {@code INTEGRATION_STATUS} line CI looks for.
 */
final class LogCapture extends AbstractAppender implements AutoCloseable {
    private final List<String> lines = new CopyOnWriteArrayList<>();
    private final LoggerContext context;
    private final Configuration configuration;
    private final String name = RunicSkills.getLOGGER().getName();
    private final LoggerConfig previous;

    LogCapture() {
        super("runicskills-log-capture", null, null, true, Property.EMPTY_ARRAY);
        context = ((org.apache.logging.log4j.core.Logger) LogManager.getLogger(name)).getContext();
        configuration = context.getConfiguration();
        previous = configuration.getLoggers().get(name);
        start();
        LoggerConfig capturing = new LoggerConfig(name, Level.DEBUG, true);
        capturing.addAppender(this, Level.DEBUG, null);
        install(capturing);
    }

    private void install(LoggerConfig config) {
        configuration.removeLogger(name);
        if (config != null) configuration.addLogger(name, config);
        context.updateLoggers();
    }

    @Override
    public void append(LogEvent event) {
        lines.add(event.getLevel() + " " + event.getMessage().getFormattedMessage());
    }

    List<String> containing(String text) {
        return lines.stream().filter(line -> line.contains(text)).toList();
    }

    @Override
    public void close() {
        install(previous);
        stop();
    }
}
