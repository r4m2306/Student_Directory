package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Represents a recurring schedule template for a room. The schedule defines a
 * first occurrence, time window, recurrence rule, and optional skipped dates.
 */
public class Schedule implements Serializable {

	@Serial
	private static final long serialVersionUID = 2L;

	/**
	 * Lifecycle state for a schedule.
	 */
	public enum Status {
		ACTIVE,
		SUSPENDED,
		CANCELLED,
	}

	public enum AttendanceStatus {
		PENDING,
		ACCEPTED,
		DECLINED;

		public boolean isRemindable() {
			return this != DECLINED;
		}
	}

	public record Attendance(AttendanceStatus status, LocalDateTime respondedAt)
		implements Serializable {}

	private final UUID id;
	private final Room room;
	private LocalDate firstOccurrenceDate;
	private LocalTime startTime;
	private LocalTime endTime;
	private final String scheduledBy;
	private RecurrenceRule recurrenceRule;
	private Status status;
	private LocalDateTime suspendedAt;
	private LocalDateTime cancelledAt;
	private final LinkedHashMap<String, Attendance> attendees;
	private final LinkedHashSet<LocalDate> skippedDates;

	@Deprecated
	public Schedule(
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String scheduledBy
	) {
		this(room, start, end, scheduledBy, RecurrencePattern.NONE);
	}

	@Deprecated
	public Schedule(
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String scheduledBy,
		RecurrencePattern recurrence
	) {
		this(UUID.randomUUID(), room, start, end, scheduledBy, recurrence);
	}

	public Schedule(
		Room room,
		LocalDate firstOccurrenceDate,
		LocalTime startTime,
		LocalTime endTime,
		String scheduledBy
	) {
		this(
			room,
			firstOccurrenceDate,
			startTime,
			endTime,
			scheduledBy,
			RecurrenceRule.none()
		);
	}

	public Schedule(
		Room room,
		LocalDate firstOccurrenceDate,
		LocalTime startTime,
		LocalTime endTime,
		String scheduledBy,
		RecurrenceRule recurrenceRule
	) {
		this(
			UUID.randomUUID(),
			room,
			firstOccurrenceDate,
			startTime,
			endTime,
			scheduledBy,
			recurrenceRule,
			Status.ACTIVE,
			null,
			null,
			Map.of(),
			Set.of()
		);
	}

	public Schedule(
		UUID id,
		Room room,
		LocalDate firstOccurrenceDate,
		LocalTime startTime,
		LocalTime endTime,
		String scheduledBy,
		RecurrenceRule recurrenceRule,
		Status status,
		LocalDateTime suspendedAt,
		LocalDateTime cancelledAt,
		Map<String, Attendance> attendees,
		Collection<LocalDate> skippedDates
	) {
		this.id = Objects.requireNonNull(id, "id");
		this.room = Objects.requireNonNull(room, "room");
		this.firstOccurrenceDate = Objects.requireNonNull(
			firstOccurrenceDate,
			"firstOccurrenceDate"
		);
		this.startTime = Objects.requireNonNull(startTime, "startTime");
		this.endTime = Objects.requireNonNull(endTime, "endTime");
		this.scheduledBy = Objects.requireNonNull(scheduledBy, "scheduledBy");
		this.recurrenceRule = recurrenceRule == null
			? RecurrenceRule.none()
			: recurrenceRule;
		this.status = Objects.requireNonNull(status, "status");
		this.suspendedAt = suspendedAt;
		this.cancelledAt = cancelledAt;
		if (!this.startTime.isBefore(this.endTime)) {
			throw new IllegalArgumentException(
				"Start time must be before end time on the same day"
			);
		}
		validateRecurrenceAnchor();
		this.attendees = new LinkedHashMap<>();
		replaceAttendees(attendees);
		this.skippedDates = new LinkedHashSet<>();
		replaceSkippedDates(skippedDates);
	}

	public Schedule(
		UUID id,
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String scheduledBy,
		RecurrenceRule recurrenceRule
	) {
		this(
			id,
			room,
			start.toLocalDate(),
			start.toLocalTime(),
			end.toLocalTime(),
			scheduledBy,
			recurrenceRule,
			Status.ACTIVE,
			null,
			null,
			Map.of(),
			Set.of()
		);
	}

	@Deprecated
	public Schedule(
		UUID id,
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String scheduledBy,
		RecurrencePattern recurrence
	) {
		this(
			id,
			room,
			start,
			end,
			scheduledBy,
			adaptLegacyRecurrence(start, recurrence)
		);
	}

	private static RecurrenceRule adaptLegacyRecurrence(
		LocalDateTime start,
		RecurrencePattern recurrence
	) {
		Objects.requireNonNull(start, "start");
		RecurrencePattern pattern = recurrence == null
			? RecurrencePattern.NONE
			: recurrence;
		return switch (pattern) {
			case NONE -> RecurrenceRule.none();
			case DAILY -> RecurrenceRule.daily();
			case WEEKLY -> RecurrenceRule.builder(
				RecurrenceRule.Frequency.WEEKLY
			)
				.daysOfWeek(List.of(start.getDayOfWeek()))
				.build();
		};
	}

	public UUID getId() {
		return id;
	}

	public Room getRoom() {
		return room;
	}

	public LocalDate getFirstOccurrenceDate() {
		return firstOccurrenceDate;
	}

	public void setFirstOccurrenceDate(LocalDate firstOccurrenceDate) {
		this.firstOccurrenceDate = Objects.requireNonNull(
			firstOccurrenceDate,
			"firstOccurrenceDate"
		);
		validateRecurrenceAnchor();
	}

	public LocalTime getStartTime() {
		return startTime;
	}

	public void setStartTime(LocalTime startTime) {
		Objects.requireNonNull(startTime, "startTime");
		if (!startTime.isBefore(endTime)) {
			throw new IllegalArgumentException(
				"Start time must be before end time on the same day"
			);
		}
		this.startTime = startTime;
	}

	public LocalTime getEndTime() {
		return endTime;
	}

	public void setEndTime(LocalTime endTime) {
		Objects.requireNonNull(endTime, "endTime");
		if (!startTime.isBefore(endTime)) {
			throw new IllegalArgumentException(
				"End time must be after start time"
			);
		}
		this.endTime = endTime;
	}

	public Duration getOccurrenceDuration() {
		return Duration.between(startTime, endTime);
	}

	public String getScheduledBy() {
		return scheduledBy;
	}

	public String getBookedBy() {
		return scheduledBy;
	}

	public boolean isOwnedBy(String username) {
		return scheduledBy.equalsIgnoreCase(username);
	}

	public RecurrenceRule getRecurrenceRule() {
		return recurrenceRule;
	}

	public void setRecurrenceRule(RecurrenceRule recurrenceRule) {
		this.recurrenceRule = recurrenceRule == null
			? RecurrenceRule.none()
			: recurrenceRule;
		validateRecurrenceAnchor();
	}

	public boolean isRecurring() {
		return recurrenceRule != null && recurrenceRule.isRecurring();
	}

	public Status getStatus() {
		return status;
	}

	public boolean isActive() {
		return status == Status.ACTIVE;
	}

	public boolean isSuspended() {
		return status == Status.SUSPENDED;
	}

	public boolean isCanceled() {
		return status == Status.CANCELLED;
	}

	public LocalDateTime getSuspendedAt() {
		return suspendedAt;
	}

	public LocalDateTime getCancelledAt() {
		return cancelledAt;
	}

	public void suspend() {
		if (status == Status.CANCELLED) {
			throw new IllegalStateException(
				"Cancelled schedules cannot be suspended"
			);
		}
		this.status = Status.SUSPENDED;
		this.suspendedAt = LocalDateTime.now();
	}

	public void resume() {
		if (status == Status.CANCELLED) {
			throw new IllegalStateException(
				"Cancelled schedules cannot be resumed"
			);
		}
		this.status = Status.ACTIVE;
		this.suspendedAt = null;
	}

	public void cancel() {
		this.status = Status.CANCELLED;
		this.cancelledAt = LocalDateTime.now();
		this.suspendedAt = null;
	}

	public Map<String, Attendance> getAttendees() {
		return Collections.unmodifiableMap(attendees);
	}

	public void setAttendance(
		String username,
		AttendanceStatus status,
		LocalDateTime respondedAt
	) {
		Objects.requireNonNull(username, "username");
		Objects.requireNonNull(status, "status");
		if (isOwnedBy(username) && status == AttendanceStatus.DECLINED) {
			throw new IllegalArgumentException(
				"Owner cannot decline their own schedule"
			);
		}
		attendees.put(username, new Attendance(status, respondedAt));
	}

	public void clearAttendance(String username) {
		Objects.requireNonNull(username, "username");
		if (isOwnedBy(username)) {
			return;
		}
		attendees.remove(username);
	}

	public Attendance getAttendance(String username) {
		Objects.requireNonNull(username, "username");
		return attendees.get(username);
	}

	public AttendanceStatus getAttendanceStatus(String username) {
		Attendance attendance = getAttendance(username);
		return attendance == null ? null : attendance.status();
	}

	public boolean isAttendee(String username) {
		Objects.requireNonNull(username, "username");
		return attendees.containsKey(username);
	}

	public void replaceAttendees(Map<String, Attendance> entries) {
		attendees.clear();
		if (entries != null) {
			entries.forEach((user, attendance) -> {
				if (attendance != null) {
					attendees.put(user, attendance);
				}
			});
		}
		attendees.putIfAbsent(
			scheduledBy,
			new Attendance(AttendanceStatus.ACCEPTED, LocalDateTime.now())
		);
	}

	public Set<LocalDate> getSkippedDates() {
		return Collections.unmodifiableSet(skippedDates);
	}

	public void skipDate(LocalDate date) {
		Objects.requireNonNull(date, "date");
		skippedDates.add(date);
	}

	public void unskipDate(LocalDate date) {
		Objects.requireNonNull(date, "date");
		skippedDates.remove(date);
	}

	public void replaceSkippedDates(Collection<LocalDate> dates) {
		skippedDates.clear();
		if (dates != null) {
			dates.stream().filter(Objects::nonNull).forEach(skippedDates::add);
		}
	}

	public void applyTemplate(
		LocalDate firstOccurrenceDate,
		LocalTime startTime,
		LocalTime endTime,
		RecurrenceRule recurrenceRule
	) {
		Objects.requireNonNull(firstOccurrenceDate, "firstOccurrenceDate");
		Objects.requireNonNull(startTime, "startTime");
		Objects.requireNonNull(endTime, "endTime");
		if (!startTime.isBefore(endTime)) {
			throw new IllegalArgumentException(
				"Start time must be before end time on the same day"
			);
		}
		this.firstOccurrenceDate = firstOccurrenceDate;
		this.startTime = startTime;
		this.endTime = endTime;
		this.recurrenceRule = recurrenceRule == null
			? RecurrenceRule.none()
			: recurrenceRule;
		validateRecurrenceAnchor();
	}

	public boolean occursOn(LocalDate date) {
		Objects.requireNonNull(date, "date");
		if (skippedDates.contains(date)) {
			return false;
		}
		return recurrenceRule.occursOn(firstOccurrenceDate, date);
	}

	public List<ScheduleOccurrence> occurrencesBetween(
		LocalDate rangeStart,
		LocalDate rangeEnd
	) {
		Objects.requireNonNull(rangeStart, "rangeStart");
		Objects.requireNonNull(rangeEnd, "rangeEnd");
		if (rangeEnd.isBefore(rangeStart)) {
			throw new IllegalArgumentException(
				"rangeEnd must be on or after rangeStart"
			);
		}
		List<LocalDate> dates = recurrenceRule.occurrencesBetween(
			firstOccurrenceDate,
			rangeStart,
			rangeEnd
		);
		List<ScheduleOccurrence> occurrences = new ArrayList<>(dates.size());
		for (LocalDate date : dates) {
			if (skippedDates.contains(date)) {
				continue;
			}
			LocalDateTime start = date.atTime(startTime);
			LocalDateTime end = date.atTime(endTime);
			occurrences.add(new ScheduleOccurrence(this, date, start, end));
		}
		return occurrences;
	}

	@Deprecated
	public LocalDateTime getStart() {
		return firstOccurrenceDate.atTime(startTime);
	}

	@Deprecated
	public void setStart(LocalDateTime start) {
		Objects.requireNonNull(start, "start");
		Duration duration = getOccurrenceDuration();
		LocalDateTime proposedEnd = start.plus(duration);
		if (!proposedEnd.toLocalDate().equals(start.toLocalDate())) {
			throw new IllegalArgumentException(
				"Existing duration no longer fits within a single day for the new start"
			);
		}
		this.firstOccurrenceDate = start.toLocalDate();
		this.startTime = start.toLocalTime();
		this.endTime = proposedEnd.toLocalTime();
		validateRecurrenceAnchor();
	}

	@Deprecated
	public LocalDateTime getEnd() {
		return firstOccurrenceDate.atTime(endTime);
	}

	@Deprecated
	public void setEnd(LocalDateTime end) {
		Objects.requireNonNull(end, "end");
		LocalDate dateComponent = end.toLocalDate();
		if (!dateComponent.equals(firstOccurrenceDate)) {
			throw new IllegalArgumentException(
				"Deprecated setEnd only supports same-day end times"
			);
		}
		setEndTime(end.toLocalTime());
	}

	private void validateRecurrenceAnchor() {
		if (recurrenceRule == null) {
			return;
		}
		if (
			!recurrenceRule.occursOn(firstOccurrenceDate, firstOccurrenceDate)
		) {
			throw new IllegalStateException(
				"First occurrence is incompatible with the provided recurrence rule"
			);
		}
	}

	@Override
	public String toString() {
		return (
			id +
			"|" +
			room.getName() +
			"|" +
			firstOccurrenceDate +
			" " +
			startTime +
			"->" +
			endTime +
			"|" +
			scheduledBy +
			"|" +
			recurrenceRule +
			"|" +
			status
		);
	}
}
