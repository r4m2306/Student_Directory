package scheduler.util;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import scheduler.model.Room;
import scheduler.model.Schedule;

/**
 * Utility for detecting time conflicts between schedules.
 */
public final class ConflictChecker {

	private ConflictChecker() {}

	public static Optional<Schedule> findConflict(
		List<Schedule> schedules,
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		UUID excludeId
	) {
		return findConflicts(schedules, room, start, end, excludeId)
			.stream()
			.findFirst();
	}

	public static List<Schedule> findConflicts(
		List<Schedule> schedules,
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		UUID excludeId
	) {
		Set<Schedule> conflicts = new LinkedHashSet<>();
		for (Schedule schedule : schedules) {
			boolean sameRoom = schedule
				.getRoom()
				.getName()
				.equalsIgnoreCase(room.getName());
			boolean differentId =
				excludeId == null || !schedule.getId().equals(excludeId);
			if (
				sameRoom &&
				differentId &&
				overlap(schedule.getStart(), schedule.getEnd(), start, end)
			) {
				conflicts.add(schedule);
			}
		}
		return List.copyOf(conflicts);
	}

	private static boolean overlap(
		LocalDateTime existingStart,
		LocalDateTime existingEnd,
		LocalDateTime requestedStart,
		LocalDateTime requestedEnd
	) {
		return (
			existingStart.isBefore(requestedEnd) &&
			requestedStart.isBefore(existingEnd)
		);
	}
}
