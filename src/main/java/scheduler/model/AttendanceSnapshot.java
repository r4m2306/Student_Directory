package scheduler.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * DTO representing a schedule attendee with RSVP metadata.
 */
public record AttendanceSnapshot(
	String username,
	Schedule.AttendanceStatus status,
	LocalDateTime respondedAt,
	boolean owner
) {
	public AttendanceSnapshot {
		Objects.requireNonNull(username, "username");
		Objects.requireNonNull(status, "status");
	}
}
