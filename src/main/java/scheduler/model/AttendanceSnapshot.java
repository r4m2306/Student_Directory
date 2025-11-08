package scheduler.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * DTO representing a booking attendee with RSVP metadata.
 */
public record AttendanceSnapshot(
	String username,
	Booking.AttendanceStatus status,
	LocalDateTime respondedAt,
	boolean owner
) {
	public AttendanceSnapshot {
		Objects.requireNonNull(username, "username");
		Objects.requireNonNull(status, "status");
	}
}
