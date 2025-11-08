package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a booking for a specific room and time range.
 */
public final class Booking implements Serializable {

	@Serial
	private static final long serialVersionUID = 1L;

	private final UUID id;
	private final Room room;
	private LocalDateTime start;
	private LocalDateTime end;
	private final String bookedBy;
	private final LinkedHashMap<String, Attendance> attendees;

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

	public Booking(
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String bookedBy
	) {
		this(
			UUID.randomUUID(),
			room,
			start,
			end,
			bookedBy,
			new LinkedHashMap<>()
		);
	}

	public Booking(
		UUID id,
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String bookedBy
	) {
		this(id, room, start, end, bookedBy, new LinkedHashMap<>());
	}

	public Booking(
		UUID id,
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String bookedBy,
		Map<String, Attendance> attendees
	) {
		this.id = Objects.requireNonNull(id, "id");
		this.room = Objects.requireNonNull(room, "room");
		this.start = Objects.requireNonNull(start, "start");
		this.end = Objects.requireNonNull(end, "end");
		this.bookedBy = Objects.requireNonNull(bookedBy, "bookedBy");
		if (!start.isBefore(end)) {
			throw new IllegalArgumentException(
				"Start time must be before end time"
			);
		}
		this.attendees = new LinkedHashMap<>();
		replaceAttendees(attendees);
	}

	public UUID getId() {
		return id;
	}

	public Room getRoom() {
		return room;
	}

	public LocalDateTime getStart() {
		return start;
	}

	public void setStart(LocalDateTime start) {
		this.start = Objects.requireNonNull(start, "start");
	}

	public LocalDateTime getEnd() {
		return end;
	}

	public void setEnd(LocalDateTime end) {
		this.end = Objects.requireNonNull(end, "end");
	}

	public String getBookedBy() {
		return bookedBy;
	}

	public boolean isOwnedBy(String username) {
		return bookedBy.equalsIgnoreCase(username);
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
				"Owner cannot decline their own booking"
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
			bookedBy,
			new Attendance(AttendanceStatus.ACCEPTED, LocalDateTime.now())
		);
	}

	@Override
	public String toString() {
		return (
			id +
			"|" +
			room.getName() +
			"|" +
			start +
			"->" +
			end +
			"|" +
			bookedBy
		);
	}
}
