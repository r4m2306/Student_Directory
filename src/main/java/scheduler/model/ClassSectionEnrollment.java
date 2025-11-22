package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Enrollment snapshot for a student inside a class section.
 */
public record ClassSectionEnrollment(
	String username,
	Status status,
	LocalDateTime joinedAt
)
	implements Serializable {
	@Serial
	private static final long serialVersionUID = 1L;

	public ClassSectionEnrollment {
		Objects.requireNonNull(username, "username");
		Objects.requireNonNull(status, "status");
	}

	public enum Status {
		ENROLLED,
		WAITLISTED,
		DROPPED,
	}
}
