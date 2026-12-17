package pl.damreboot.ownledger.system.internal;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;

class LogBufferTest {

    private final LoggerContext context = new LoggerContext();

    private LoggingEvent event(Level level, String message) {
        var event = new LoggingEvent();
        event.setLoggerContext(context);
        event.setLoggerName("pl.damreboot.ownledger.documents.internal.Reader");
        event.setLevel(level);
        event.setMessage(message);
        event.setThreadName("main");
        event.setTimeStamp(1_000);
        return event;
    }

    @Test
    void keepsOnlyTheNewestLines() {
        var buffer = new LogBuffer();
        try {
            for (var i = 0; i < LogBuffer.CAPACITY + 5; i++) {
                buffer.doAppend(event(Level.INFO, "line " + i));
            }
            var lines = buffer.lines(Level.TRACE, "", 0, LogBuffer.CAPACITY);
            var mine =
                    lines.stream().filter(l -> l.message().startsWith("line ")).toList();
            assertThat(mine).hasSize(LogBuffer.CAPACITY);
            assertThat(mine.getFirst().message()).isEqualTo("line 5");
            assertThat(mine.getLast().message()).isEqualTo("line " + (LogBuffer.CAPACITY + 4));
        } finally {
            buffer.destroy();
        }
    }

    @Test
    void filtersByLevelTextAndSequenceAndLimit() {
        var buffer = new LogBuffer();
        try {
            buffer.doAppend(event(Level.DEBUG, "debug detail"));
            buffer.doAppend(event(Level.INFO, "Document read"));
            buffer.doAppend(event(Level.WARN, "OCR slow"));
            buffer.doAppend(event(Level.ERROR, "OCR failed"));

            assertThat(buffer.lines(Level.WARN, "", 0, 10))
                    .extracting(LogBuffer.LogLine::message)
                    .containsExactly("OCR slow", "OCR failed");
            assertThat(buffer.lines(Level.INFO, "ocr", 0, 10)).hasSize(2);
            assertThat(buffer.lines(Level.INFO, "reader", 0, 10)).hasSize(3);
            assertThat(buffer.lines(Level.INFO, "", 0, 1))
                    .extracting(LogBuffer.LogLine::message)
                    .containsExactly("OCR failed");
            var second = buffer.lines(Level.TRACE, "", 0, 10).get(1).seq();
            assertThat(buffer.lines(Level.TRACE, "", second, 10))
                    .extracting(LogBuffer.LogLine::message)
                    .containsExactly("OCR slow", "OCR failed");
        } finally {
            buffer.destroy();
        }
    }

    @Test
    void shortensLoggerNames() {
        assertThat(LogBuffer.shortName("pl.damreboot.ownledger.documents.internal.Reader"))
                .isEqualTo("p.d.o.d.i.Reader");
        assertThat(LogBuffer.shortName("Main")).isEqualTo("Main");
    }
}
