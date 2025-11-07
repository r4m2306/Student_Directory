package scheduler.util;

import java.io.PrintStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * Lightweight logger with adjustable verbosity for consistent console output.
 */
public final class Logger {

	public enum Level {
		TRACE(10),
		DEBUG(20),
		INFO(30),
		WARN(40),
		ERROR(50);

		private final int weight;

		Level(int weight) {
			this.weight = weight;
		}

		boolean allows(Level candidate) {
			return candidate.weight >= this.weight;
		}

		static Level parse(String value, Level fallback) {
			if (value == null || value.isBlank()) {
				return fallback;
			}
			try {
				return Level.valueOf(value.trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException ex) {
				return fallback;
			}
		}
	}

	private static final DateTimeFormatter TIMESTAMP =
		DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
	private static volatile Level currentLevel = resolveInitialLevel();

	private final String category;

	private Logger(String category) {
		this.category = category;
	}

	public static Logger forClass(Class<?> type) {
		Objects.requireNonNull(type, "type");
		return new Logger(type.getSimpleName());
	}

	public static Logger forCategory(String category) {
		Objects.requireNonNull(category, "category");
		return new Logger(category);
	}

	public static void setLevel(Level level) {
		currentLevel = Objects.requireNonNull(level, "level");
	}

	public static Level getLevel() {
		return currentLevel;
	}

	public void trace(String message, Object... args) {
		log(Level.TRACE, message, args);
	}

	public void debug(String message, Object... args) {
		log(Level.DEBUG, message, args);
	}

	public void info(String message, Object... args) {
		log(Level.INFO, message, args);
	}

	public void warn(String message, Object... args) {
		log(Level.WARN, message, args);
	}

	public void error(String message, Object... args) {
		log(Level.ERROR, message, args);
	}

	private void log(Level level, String template, Object... args) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(template, "template");
		Level threshold = currentLevel;
		if (!threshold.allows(level)) {
			return;
		}
		String timestamp = TIMESTAMP.format(LocalDateTime.now());
		String payload = format(template, args);
		String line = String.format(
			Locale.ROOT,
			"[%s] %s %-5s %s",
			timestamp,
			category,
			level.name(),
			payload
		);
		PrintStream sink = level.weight >= Level.WARN.weight
			? System.err
			: System.out;
		synchronized (sink) {
			sink.println(line);
		}
	}

	private static Level resolveInitialLevel() {
		String property = System.getProperty("scheduler.logLevel");
		if (property == null) {
			property = System.getenv("SCHEDULER_LOG_LEVEL");
		}
		return Level.parse(property, Level.INFO);
	}

	private static String format(String template, Object... args) {
		if (args == null || args.length == 0) {
			return template;
		}
		return String.format(Locale.ROOT, template, args);
	}
}
