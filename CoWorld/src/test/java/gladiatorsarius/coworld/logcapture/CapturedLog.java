package gladiatorsarius.coworld.logcapture;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.util.ArrayList;
import java.util.List;

/**
 * The lines one CoWorld logger emits, recorded so a test can assert them.
 *
 * <p>A log line is behaviour: {@code docs/loggingmessages.md} tells an operator what each one means, and the catalog
 * test keeps the docs and the calls in step. What neither of them proves is that the call still runs, so a line
 * removed from a branch would go unnoticed. This records what the logger actually received, formatted the way the
 * operator reads it, and a test can then assert the level and the message.
 *
 * <p>It attaches to the logger by name and sets it to {@link Level#ALL}, because the test JVM's root level is
 * {@code WARN} for most backends and would swallow the lines under test. Both are restored by {@link #close()}, so
 * the capture must be closed by the test that opened it.
 *
 * <p>Test sources only: nothing in the mod depends on this.
 */
public final class CapturedLog extends AbstractAppender implements AutoCloseable {
	private final Logger logger;
	private final Level previousLevel;
	private final List<Line> lines = new ArrayList<>();

	/** One recorded line: the level it was logged at and the message with its arguments filled in. */
	public record Line(String level, String message) {
		@Override
		public String toString() {
			return level + " " + message;
		}
	}

	private CapturedLog(Logger logger) {
		super("coworld-test-capture-" + logger.getName(), null, null, true, Property.EMPTY_ARRAY);
		this.logger = logger;
		this.previousLevel = logger.getLevel();
	}

	/**
	 * Starts recording the logger with this name: {@code CoWorldCommon}, {@code CoWorldServer} or
	 * {@code CoWorldClient}, the three {@code docs/logging.md} names.
	 */
	public static CapturedLog attach(String loggerName) {
		Logger logger = (Logger) LogManager.getLogger(loggerName);
		CapturedLog capture = new CapturedLog(logger);
		capture.start();
		logger.addAppender(capture);
		logger.setLevel(Level.ALL);
		return capture;
	}

	@Override
	public void append(LogEvent event) {
		lines.add(new Line(event.getLevel().name(), event.getMessage().getFormattedMessage()));
	}

	/** Every line recorded so far, oldest first. */
	public List<Line> lines() {
		return List.copyOf(lines);
	}

	/** The message of the one line that starts with {@code prefix}, failing when none or several match. */
	public String only(String prefix) {
		List<Line> matching = lines.stream().filter(line -> line.message().startsWith(prefix)).toList();
		if (matching.size() != 1) {
			throw new AssertionError("expected exactly one line starting with '" + prefix + "', got " + lines);
		}
		return matching.getFirst().level();
	}

	/** Whether a line with this level and this exact message was recorded. */
	public boolean has(String level, String message) {
		return lines.contains(new Line(level, message));
	}

	@Override
	public void close() {
		logger.removeAppender(this);
		logger.setLevel(previousLevel);
		stop();
	}
}
