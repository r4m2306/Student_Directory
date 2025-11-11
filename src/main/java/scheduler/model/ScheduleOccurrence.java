package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a single dated instance generated from a recurring schedule.
 */
public record ScheduleOccurrence(
	Schedule schedule,
	LocalDate date,
	LocalDateTime start,
	LocalDateTime end
)
	implements Serializable {
	@Serial
	private static final long serialVersionUID = 1L;

	public ScheduleOccurrence {
		Objects.requireNonNull(schedule, "schedule");
		Objects.requireNonNull(date, "date");
		Objects.requireNonNull(start, "start");
		Objects.requireNonNull(end, "end");
		if (!start.isBefore(end)) {
			throw new IllegalArgumentException(
				"Occurrence start must be before end"
			);
		}
	}
}
