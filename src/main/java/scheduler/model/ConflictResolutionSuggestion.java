package scheduler.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Suggested alternate scheduling option offered when a schedule conflicts.
 */
public record ConflictResolutionSuggestion(
	Type type,
	String roomName,
	LocalDateTime start,
	LocalDateTime end,
	String description
) {
	public ConflictResolutionSuggestion {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(roomName, "roomName");
		Objects.requireNonNull(start, "start");
		Objects.requireNonNull(end, "end");
		Objects.requireNonNull(description, "description");
	}

	public enum Type {
		ALTERNATE_ROOM,
		ADJUST_TIME,
	}
}
