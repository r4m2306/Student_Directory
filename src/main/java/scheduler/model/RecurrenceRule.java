package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Describes how a schedule repeats over time. The rule is evaluated relative to
 * the schedule's first occurrence date.
 */
public final class RecurrenceRule implements Serializable {

	@Serial
	private static final long serialVersionUID = 1L;

	/**
	 * Supported recurrence frequencies.
	 */
	public enum Frequency {
		NONE,
		DAILY,
		WEEKLY,
		MONTHLY,
	}

	/**
	 * Ordinal for a weekday within a month, e.g. FIRST Monday or LAST Friday.
	 */
	public enum WeekOfMonth {
		FIRST(1),
		SECOND(2),
		THIRD(3),
		FOURTH(4),
		LAST(-1);

		private final int value;

		WeekOfMonth(int value) {
			this.value = value;
		}

		public int value() {
			return value;
		}
	}

	/**
	 * Combination of a {@link WeekOfMonth} ordinal and {@link DayOfWeek}.
	 */
	public record WeekdayInMonth(WeekOfMonth weekOfMonth, DayOfWeek dayOfWeek)
		implements Serializable {
		public WeekdayInMonth {
			Objects.requireNonNull(weekOfMonth, "weekOfMonth");
			Objects.requireNonNull(dayOfWeek, "dayOfWeek");
		}
	}

	private final Frequency frequency;
	private final int interval;
	private final List<DayOfWeek> daysOfWeek;
	private final List<Integer> daysOfMonth;
	private final List<WeekdayInMonth> weekdaysInMonth;
	private final LocalDate until;
	private final Integer occurrenceCount;

	private RecurrenceRule(Builder builder) {
		this.frequency = builder.frequency;
		this.interval = builder.interval;
		this.daysOfWeek = List.copyOf(builder.daysOfWeek);
		this.daysOfMonth = List.copyOf(builder.daysOfMonth);
		this.weekdaysInMonth = List.copyOf(builder.weekdaysInMonth);
		this.until = builder.until;
		this.occurrenceCount = builder.occurrenceCount;
	}

	public Frequency frequency() {
		return frequency;
	}

	public int interval() {
		return interval;
	}

	public List<DayOfWeek> daysOfWeek() {
		return daysOfWeek;
	}

	public List<Integer> daysOfMonth() {
		return daysOfMonth;
	}

	public List<WeekdayInMonth> weekdaysInMonth() {
		return weekdaysInMonth;
	}

	public Optional<LocalDate> until() {
		return Optional.ofNullable(until);
	}

	public Optional<Integer> occurrenceCount() {
		return Optional.ofNullable(occurrenceCount);
	}

	public boolean isRecurring() {
		if (frequency == Frequency.NONE) {
			return false;
		}
		return occurrenceCount == null || occurrenceCount.intValue() > 1;
	}

	public boolean isFinite() {
		return (
			occurrenceCount != null ||
			until != null ||
			frequency == Frequency.NONE
		);
	}

	public boolean neverOccurs() {
		return (
			frequency == Frequency.NONE &&
			(occurrenceCount != null && occurrenceCount == 0)
		);
	}

	/**
	 * Generates the occurrence dates between the provided bounds, inclusive.
	 */
	public List<LocalDate> occurrencesBetween(
		LocalDate firstOccurrence,
		LocalDate rangeStart,
		LocalDate rangeEnd
	) {
		Objects.requireNonNull(firstOccurrence, "firstOccurrence");
		Objects.requireNonNull(rangeStart, "rangeStart");
		Objects.requireNonNull(rangeEnd, "rangeEnd");
		if (rangeEnd.isBefore(rangeStart)) {
			throw new IllegalArgumentException(
				"rangeEnd must be on or after rangeStart"
			);
		}

		if (occurrenceCount != null && occurrenceCount <= 0) {
			return List.of();
		}

		if (frequency == Frequency.NONE) {
			if (occurrenceCount != null && occurrenceCount == 0) {
				return List.of();
			}
			if (
				firstOccurrence.isBefore(rangeStart) ||
				firstOccurrence.isAfter(rangeEnd)
			) {
				return List.of();
			}
			if (until != null && firstOccurrence.isAfter(until)) {
				return List.of();
			}
			return List.of(firstOccurrence);
		}

		List<LocalDate> results = new ArrayList<>();
		LocalDate pointer = firstOccurrence;
		int emitted = 0;

		// Guard against impossible patterns to avoid endless loops.
		validateAnchor(pointer);

		while (!pointer.isAfter(rangeEnd)) {
			if (until != null && pointer.isAfter(until)) {
				break;
			}
			if (occurrenceCount != null && emitted >= occurrenceCount) {
				break;
			}
			if (!pointer.isBefore(rangeStart)) {
				results.add(pointer);
			}
			emitted++;
			Optional<LocalDate> next = findNextOccurrence(
				firstOccurrence,
				pointer
			);
			if (next.isEmpty()) {
				break;
			}
			pointer = next.get();
		}
		return results;
	}

	/**
	 * Determines whether the rule produces an occurrence on the specified date.
	 */
	public boolean occursOn(LocalDate firstOccurrence, LocalDate candidate) {
		Objects.requireNonNull(firstOccurrence, "firstOccurrence");
		Objects.requireNonNull(candidate, "candidate");
		if (candidate.isBefore(firstOccurrence)) {
			return false;
		}
		if (until != null && candidate.isAfter(until)) {
			return false;
		}
		if (frequency == Frequency.NONE) {
			return (
				candidate.equals(firstOccurrence) &&
				(occurrenceCount == null || occurrenceCount > 0)
			);
		}
		if (occurrenceCount != null) {
			int ordinal = ordinalIndex(firstOccurrence, candidate);
			if (ordinal < 0 || ordinal >= occurrenceCount) {
				return false;
			}
		}
		return matches(firstOccurrence, candidate);
	}

	private Optional<LocalDate> findNextOccurrence(
		LocalDate firstOccurrence,
		LocalDate current
	) {
		if (frequency == Frequency.NONE) {
			return Optional.empty();
		}
		LocalDate candidate = current.plusDays(1);
		int safety = 0;
		while (true) {
			if (until != null && candidate.isAfter(until)) {
				return Optional.empty();
			}
			if (matches(firstOccurrence, candidate)) {
				return Optional.of(candidate);
			}
			candidate = candidate.plusDays(1);
			safety++;
			if (safety > 366 * 10) { // ten-year safety net to avoid unbounded loops
				return Optional.empty();
			}
		}
	}

	private boolean matches(LocalDate firstOccurrence, LocalDate candidate) {
		if (candidate.isBefore(firstOccurrence)) {
			return false;
		}
		return switch (frequency) {
			case NONE -> candidate.equals(firstOccurrence);
			case DAILY -> matchesDaily(firstOccurrence, candidate);
			case WEEKLY -> matchesWeekly(firstOccurrence, candidate);
			case MONTHLY -> matchesMonthly(firstOccurrence, candidate);
		};
	}

	private boolean matchesDaily(
		LocalDate firstOccurrence,
		LocalDate candidate
	) {
		long days = ChronoUnit.DAYS.between(firstOccurrence, candidate);
		return days >= 0 && days % interval == 0;
	}

	private boolean matchesWeekly(
		LocalDate firstOccurrence,
		LocalDate candidate
	) {
		if (daysOfWeek.isEmpty()) {
			return false;
		}
		if (!daysOfWeek.contains(candidate.getDayOfWeek())) {
			return false;
		}
		long weeks = ChronoUnit.WEEKS.between(firstOccurrence, candidate);
		return weeks >= 0 && weeks % interval == 0;
	}

	private boolean matchesMonthly(
		LocalDate firstOccurrence,
		LocalDate candidate
	) {
		long months = ChronoUnit.MONTHS.between(
			firstOccurrence.withDayOfMonth(1),
			candidate.withDayOfMonth(1)
		);
		if (months < 0 || months % interval != 0) {
			return false;
		}

		boolean matchesDay = false;
		if (!daysOfMonth.isEmpty()) {
			matchesDay = daysOfMonth.contains(candidate.getDayOfMonth());
		}

		boolean matchesWeekday = false;
		if (!weekdaysInMonth.isEmpty()) {
			for (WeekdayInMonth pattern : weekdaysInMonth) {
				LocalDate resolved = resolveWeekdayInMonth(candidate, pattern);
				if (resolved != null && resolved.equals(candidate)) {
					matchesWeekday = true;
					break;
				}
			}
		}

		if (daysOfMonth.isEmpty() && weekdaysInMonth.isEmpty()) {
			return candidate.getDayOfMonth() == firstOccurrence.getDayOfMonth();
		}

		return matchesDay || matchesWeekday;
	}

	private LocalDate resolveWeekdayInMonth(
		LocalDate candidate,
		WeekdayInMonth pattern
	) {
		LocalDate monthBase = candidate.withDayOfMonth(1);
		return switch (pattern.weekOfMonth) {
			case FIRST -> monthBase.with(
				TemporalAdjusters.firstInMonth(pattern.dayOfWeek)
			);
			case SECOND -> monthBase.with(
				TemporalAdjusters.dayOfWeekInMonth(2, pattern.dayOfWeek)
			);
			case THIRD -> monthBase.with(
				TemporalAdjusters.dayOfWeekInMonth(3, pattern.dayOfWeek)
			);
			case FOURTH -> monthBase.with(
				TemporalAdjusters.dayOfWeekInMonth(4, pattern.dayOfWeek)
			);
			case LAST -> monthBase.with(
				TemporalAdjusters.lastInMonth(pattern.dayOfWeek)
			);
		};
	}

	private int ordinalIndex(LocalDate firstOccurrence, LocalDate candidate) {
		if (!matches(firstOccurrence, candidate)) {
			return -1;
		}
		if (frequency == Frequency.NONE) {
			return candidate.equals(firstOccurrence) ? 0 : -1;
		}
		int index = 0;
		LocalDate pointer = firstOccurrence;
		while (pointer.isBefore(candidate)) {
			Optional<LocalDate> next = findNextOccurrence(
				firstOccurrence,
				pointer
			);
			if (next.isEmpty()) {
				return -1;
			}
			pointer = next.get();
			index++;
		}
		return pointer.equals(candidate) ? index : -1;
	}

	private void validateAnchor(LocalDate firstOccurrence) {
		switch (frequency) {
			case NONE, DAILY -> {
				// nothing to validate
			}
			case WEEKLY -> {
				if (daysOfWeek.isEmpty()) {
					throw new IllegalStateException(
						"Weekly recurrence requires at least one weekday"
					);
				}
				if (!daysOfWeek.contains(firstOccurrence.getDayOfWeek())) {
					throw new IllegalStateException(
						"First occurrence must fall on one of the configured weekdays"
					);
				}
			}
			case MONTHLY -> {
				if (daysOfMonth.isEmpty() && weekdaysInMonth.isEmpty()) {
					// default to the day-of-month of the first occurrence
				}
			}
		}
	}

	public static Builder builder(Frequency frequency) {
		return new Builder(frequency);
	}

	public static RecurrenceRule none() {
		return builder(Frequency.NONE).build();
	}

	public static RecurrenceRule daily() {
		return builder(Frequency.DAILY).build();
	}

	public static RecurrenceRule weekly(DayOfWeek... daysOfWeek) {
		return builder(Frequency.WEEKLY)
			.daysOfWeek(Arrays.asList(daysOfWeek))
			.build();
	}

	public static RecurrenceRule monthlyByDayOfMonth(Integer... days) {
		return builder(Frequency.MONTHLY)
			.daysOfMonth(Arrays.asList(days))
			.build();
	}

	@Override
	public String toString() {
		return (
			"RecurrenceRule{" +
			"frequency=" +
			frequency +
			", interval=" +
			interval +
			", daysOfWeek=" +
			daysOfWeek +
			", daysOfMonth=" +
			daysOfMonth +
			", weekdaysInMonth=" +
			weekdaysInMonth +
			", until=" +
			until +
			", occurrenceCount=" +
			occurrenceCount +
			'}'
		);
	}

	public static final class Builder {

		private final Frequency frequency;
		private int interval = 1;
		private final Set<DayOfWeek> daysOfWeek = new LinkedHashSet<>();
		private final Set<Integer> daysOfMonth = new LinkedHashSet<>();
		private final Set<WeekdayInMonth> weekdaysInMonth =
			new LinkedHashSet<>();
		private LocalDate until;
		private Integer occurrenceCount;

		private Builder(Frequency frequency) {
			this.frequency = Objects.requireNonNull(frequency, "frequency");
		}

		public Builder interval(int interval) {
			if (interval < 1) {
				throw new IllegalArgumentException(
					"interval must be at least 1"
				);
			}
			this.interval = interval;
			return this;
		}

		public Builder daysOfWeek(Collection<DayOfWeek> days) {
			daysOfWeek.clear();
			if (days != null) {
				days.forEach(this::addDayOfWeek);
			}
			return this;
		}

		public Builder addDayOfWeek(DayOfWeek day) {
			if (day != null) {
				daysOfWeek.add(day);
			}
			return this;
		}

		public Builder daysOfMonth(Collection<Integer> days) {
			daysOfMonth.clear();
			if (days != null) {
				days.forEach(this::addDayOfMonth);
			}
			return this;
		}

		public Builder addDayOfMonth(Integer day) {
			if (day == null) {
				return this;
			}
			int value = day;
			if (value < 1 || value > 31) {
				throw new IllegalArgumentException(
					"day of month must be between 1 and 31 inclusive"
				);
			}
			daysOfMonth.add(value);
			return this;
		}

		public Builder weekdaysInMonth(Collection<WeekdayInMonth> patterns) {
			weekdaysInMonth.clear();
			if (patterns != null) {
				patterns.forEach(this::addWeekdayInMonth);
			}
			return this;
		}

		public Builder addWeekdayInMonth(WeekdayInMonth pattern) {
			if (pattern != null) {
				weekdaysInMonth.add(pattern);
			}
			return this;
		}

		public Builder until(LocalDate until) {
			this.until = until;
			return this;
		}

		public Builder occurrenceCount(Integer count) {
			if (count != null && count < 0) {
				throw new IllegalArgumentException(
					"occurrenceCount cannot be negative"
				);
			}
			this.occurrenceCount = count;
			return this;
		}

		public RecurrenceRule build() {
			switch (frequency) {
				case NONE -> {}
				case DAILY -> {
					// nothing extra
				}
				case WEEKLY -> {
					if (daysOfWeek.isEmpty()) {
						throw new IllegalStateException(
							"Weekly recurrence requires at least one weekday"
						);
					}
				}
				case MONTHLY -> {
					if (daysOfMonth.isEmpty() && weekdaysInMonth.isEmpty()) {
						// default to day-of-month of first occurrence; handled in Schedule validation
					}
				}
			}
			return new RecurrenceRule(this);
		}
	}

	/**
	 * Returns the configured weekdays sorted according to ISO ordering.
	 */
	public List<DayOfWeek> sortedWeekdays() {
		if (daysOfWeek.isEmpty()) {
			return List.of();
		}
		TreeSet<DayOfWeek> sorted = new TreeSet<>((a, b) ->
			Integer.compare(a.getValue(), b.getValue())
		);
		sorted.addAll(daysOfWeek);
		return List.copyOf(sorted);
	}

	/**
	 * Returns the configured month days sorted ascending.
	 */
	public List<Integer> sortedMonthDays() {
		if (daysOfMonth.isEmpty()) {
			return List.of();
		}
		List<Integer> copy = new ArrayList<>(daysOfMonth);
		Collections.sort(copy);
		return List.copyOf(copy);
	}

	public String describe(Locale locale) {
		Objects.requireNonNull(locale, "locale");
		return switch (frequency) {
			case NONE -> "Does not repeat";
			case DAILY -> interval == 1
				? "Repeats daily"
				: String.format(locale, "Repeats every %d days", interval);
			case WEEKLY -> {
				String days = daysOfWeek.isEmpty()
					? ""
					: daysOfWeek
						.stream()
						.sorted((a, b) ->
							Integer.compare(a.getValue(), b.getValue())
						)
						.map(day ->
							day.getDisplayName(
								java.time.format.TextStyle.SHORT,
								locale
							)
						)
						.reduce((a, b) -> a + ", " + b)
						.orElse("");
				yield interval == 1
					? String.format(locale, "Repeats weekly on %s", days)
					: String.format(
						locale,
						"Repeats every %d weeks on %s",
						interval,
						days
					);
			}
			case MONTHLY -> interval == 1
				? "Repeats monthly"
				: String.format(locale, "Repeats every %d months", interval);
		};
	}
}
