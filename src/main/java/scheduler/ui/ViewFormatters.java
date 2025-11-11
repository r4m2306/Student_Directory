package scheduler.ui;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import scheduler.model.Schedule;

/**
 * Shared formatting helpers used across UI sections.
 */
public final class ViewFormatters {

	public static final DateTimeFormatter DATE_TIME_FORMAT =
		DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	public static final DateTimeFormatter TIME_FORMAT =
		DateTimeFormatter.ofPattern("HH:mm");
	public static final DateTimeFormatter DISPLAY_DATE_FORMAT =
		DateTimeFormatter.ofPattern("EEE, MMM d yyyy");

	private ViewFormatters() {}

	public static String formatDurationMinutes(long minutes) {
		if (minutes <= 0) {
			return "0m";
		}
		long hours = minutes / 60;
		long remaining = minutes % 60;
		if (hours > 0 && remaining > 0) {
			return hours + "h " + remaining + "m";
		}
		if (hours > 0) {
			return hours + "h";
		}
		return remaining + "m";
	}

	public static String formatPercentage(double fraction) {
		double percentage = Math.max(0.0, fraction) * 100.0;
		if (percentage >= 100.0) {
			return String.format(Locale.ROOT, "%.0f%%", percentage);
		}
		return String.format(Locale.ROOT, "%.1f%%", percentage);
	}

	public static String scheduleDisplayName(Schedule schedule) {
		LocalDateTime start = schedule
			.getFirstOccurrenceDate()
			.atTime(schedule.getStartTime());
		LocalDateTime end = schedule
			.getFirstOccurrenceDate()
			.atTime(schedule.getEndTime());
		boolean sameDay = start.toLocalDate().equals(end.toLocalDate());
		StringBuilder builder = new StringBuilder();
		builder
			.append(start.format(DISPLAY_DATE_FORMAT))
			.append(' ')
			.append(start.format(TIME_FORMAT))
			.append(" - ");
		if (sameDay) {
			builder.append(end.format(TIME_FORMAT));
		} else {
			builder
				.append(end.format(DISPLAY_DATE_FORMAT))
				.append(' ')
				.append(end.format(TIME_FORMAT));
		}
		String relative = describeRelativeDate(start.toLocalDate());
		if (!relative.isEmpty()) {
			builder.append(" (").append(relative).append(')');
		}
		return builder.toString();
	}

	public static String describeRelativeDate(LocalDate date) {
		long days = ChronoUnit.DAYS.between(LocalDate.now(), date);
		if (days == 0) {
			return "Today";
		}
		if (days == 1) {
			return "Tomorrow";
		}
		if (days == -1) {
			return "Yesterday";
		}
		if (days > 1) {
			return "In " + days + " days";
		}
		long pastDays = Math.abs(days);
		return pastDays == 1 ? "1 day ago" : pastDays + " days ago";
	}

	public static String formatSchedule(Schedule schedule) {
		return (
			schedule.getRoom().getName() +
			" | " +
			scheduleDisplayName(schedule) +
			" | " +
			schedule.getBookedBy()
		);
	}

	public static String nullToEmpty(String value) {
		return value == null ? "" : value;
	}

	public static LocalTime parseTime(String text) {
		try {
			return LocalTime.parse(text.trim(), TIME_FORMAT);
		} catch (DateTimeParseException ex) {
			throw new IllegalArgumentException("Time must match HH:mm");
		}
	}
}
