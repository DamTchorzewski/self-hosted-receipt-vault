package pl.damreboot.ownledger.system.internal;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.AppenderBase;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/**
 * The latest lines of the server's own log, kept in memory for the System page: the same events the console (and so
 * {@code docker compose logs app}) prints, without reading files or the Docker socket. Only the newest
 * {@link #CAPACITY} are kept; nothing is written anywhere.
 */
@Component
class LogBuffer extends AppenderBase<ILoggingEvent> implements DisposableBean {

    static final int CAPACITY = 1000;
    private static final int MAX_MESSAGE = 4000;

    /** One log line; {@code error} is the exception's class and message, without the stack. */
    record LogLine(
            long seq,
            Instant at,
            String level,
            String logger,
            String thread,
            String message,
            @Nullable String error) {}

    private final ArrayDeque<LogLine> lines = new ArrayDeque<>(CAPACITY);
    private long sequence;

    LogBuffer() {
        setName("ownledger-log-buffer");
        if (LoggerFactory.getILoggerFactory() instanceof LoggerContext context) {
            setContext(context);
            start();
            context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(this);
        }
    }

    @Override
    protected void append(ILoggingEvent event) {
        var message = event.getFormattedMessage();
        if (message == null) {
            message = "";
        }
        if (message.length() > MAX_MESSAGE) {
            message = message.substring(0, MAX_MESSAGE) + "…";
        }
        var line = new LogLine(
                0,
                Instant.ofEpochMilli(event.getTimeStamp()),
                event.getLevel().toString(),
                shortName(event.getLoggerName()),
                event.getThreadName() == null ? "" : event.getThreadName(),
                message,
                error(event.getThrowableProxy()));
        synchronized (lines) {
            line = new LogLine(
                    ++sequence, line.at(), line.level(), line.logger(), line.thread(), line.message(), line.error());
            if (lines.size() == CAPACITY) {
                lines.removeFirst();
            }
            lines.addLast(line);
        }
    }

    /**
     * The newest lines at or above a level, oldest first.
     *
     * @param minimum the lowest level shown (TRACE, DEBUG, INFO, WARN or ERROR)
     * @param contains only lines whose message or logger contains this, ignoring case; empty for all
     * @param after only lines newer than this sequence number (for following the log); 0 for all
     * @param limit how many lines at most
     */
    List<LogLine> lines(Level minimum, String contains, long after, int limit) {
        var needle = contains.toLowerCase(Locale.ROOT);
        List<LogLine> snapshot;
        synchronized (lines) {
            snapshot = new ArrayList<>(lines);
        }
        var found = new ArrayList<LogLine>();
        for (var i = snapshot.size() - 1; i >= 0 && found.size() < limit; i--) {
            var line = snapshot.get(i);
            if (line.seq() <= after) {
                break;
            }
            if (!Level.toLevel(line.level()).isGreaterOrEqual(minimum)) {
                continue;
            }
            if (!needle.isEmpty()
                    && !line.message().toLowerCase(Locale.ROOT).contains(needle)
                    && !line.logger().toLowerCase(Locale.ROOT).contains(needle)) {
                continue;
            }
            found.add(line);
        }
        return found.reversed();
    }

    @Override
    public void destroy() {
        if (getContext() instanceof LoggerContext context) {
            context.getLogger(Logger.ROOT_LOGGER_NAME).detachAppender(this);
        }
        stop();
    }

    /** {@code pl.damreboot.ownledger.documents.internal.Reader} becomes {@code p.d.o.d.i.Reader}. */
    static String shortName(String logger) {
        var last = logger.lastIndexOf('.');
        if (last < 0) {
            return logger;
        }
        var name = new StringBuilder();
        var start = 0;
        while (start < last) {
            var dot = logger.indexOf('.', start);
            if (dot > start) {
                name.append(logger.charAt(start)).append('.');
            }
            start = dot + 1;
        }
        return name.append(logger.substring(last + 1)).toString();
    }

    private static @Nullable String error(@Nullable IThrowableProxy proxy) {
        if (proxy == null) {
            return null;
        }
        var message = proxy.getMessage();
        return message == null ? proxy.getClassName() : proxy.getClassName() + ": " + message;
    }
}
