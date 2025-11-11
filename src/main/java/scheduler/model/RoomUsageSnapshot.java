package scheduler.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Captures aggregated usage metrics for a room within a given analysis window.
 */
public record RoomUsageSnapshot(
	Room room,
	long windowMinutes,
	long occupiedMinutes,
	long totalScheduleMinutes,
	int scheduleCount,
	int maxConcurrentSchedules,
	List<ScheduleSlice> scheduleSlices
) {
	public RoomUsageSnapshot {
		Objects.requireNonNull(room, "room");
		Objects.requireNonNull(scheduleSlices, "scheduleSlices");
		scheduleSlices = List.copyOf(scheduleSlices);
	}

	public double utilizationFraction() {
		return windowMinutes <= 0
			? 0.0
			: (double) occupiedMinutes / windowMinutes;
	}

	public long idleMinutes() {
		return Math.max(windowMinutes - occupiedMinutes, 0L);
	}

	public double loadFactor() {
		return windowMinutes <= 0
			? 0.0
			: (double) totalScheduleMinutes / windowMinutes;
	}

	public boolean hasOverlaps() {
		return maxConcurrentSchedules > 1;
	}

	/**
	 * Represents the portion of a booking that lies within the analysis window.
	 */
	public record ScheduleSlice(
		Schedule schedule,
		LocalDateTime sliceStart,
		LocalDateTime sliceEnd,
		boolean clippedStart,
		boolean clippedEnd
	) {
		public ScheduleSlice {
			Objects.requireNonNull(schedule, "schedule");
			Objects.requireNonNull(sliceStart, "sliceStart");
			Objects.requireNonNull(sliceEnd, "sliceEnd");
			if (!sliceStart.isBefore(sliceEnd)) {
				throw new IllegalArgumentException(
					"Slice must have positive duration"
				);
			}
		}

		public long sliceMinutes() {
			return Math.max(
				Duration.between(sliceStart, sliceEnd).toMinutes(),
				0L
			);
		}
	}
}
