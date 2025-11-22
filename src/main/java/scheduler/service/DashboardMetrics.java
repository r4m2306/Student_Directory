package scheduler.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import scheduler.model.Schedule;

/**
 * Snapshot of high-level scheduling insights for dashboard views.
 */
public record DashboardMetrics(
	LocalDate rangeStart,
	LocalDate rangeEnd,
	List<Schedule> upcomingSchedules,
	List<PendingApproval> pendingApprovals,
	long occupiedMinutes,
	long idleMinutes,
	double averageUtilization,
	int totalUsers,
	int totalRooms,
	int schedulesToday,
	int schedulesCreatedToday,
	int currentCapacity,
	int maxCapacity,
	int totalClassSections,
	int activeClassSections,
	int draftClassSections,
	int archivedClassSections
) {
	public DashboardMetrics {
		Objects.requireNonNull(rangeStart, "rangeStart");
		Objects.requireNonNull(rangeEnd, "rangeEnd");
		upcomingSchedules = List.copyOf(upcomingSchedules);
		pendingApprovals = List.copyOf(pendingApprovals);
		if (occupiedMinutes < 0L) {
			throw new IllegalArgumentException(
				"occupiedMinutes cannot be negative"
			);
		}
		if (idleMinutes < 0L) {
			throw new IllegalArgumentException(
				"idleMinutes cannot be negative"
			);
		}
		if (totalUsers < 0) {
			throw new IllegalArgumentException("totalUsers cannot be negative");
		}
		if (totalRooms < 0) {
			throw new IllegalArgumentException("totalRooms cannot be negative");
		}
		if (schedulesToday < 0) {
			throw new IllegalArgumentException(
				"schedulesToday cannot be negative"
			);
		}
		if (schedulesCreatedToday < 0) {
			throw new IllegalArgumentException(
				"schedulesCreatedToday cannot be negative"
			);
		}
		if (currentCapacity < 0) {
			throw new IllegalArgumentException(
				"currentCapacity cannot be negative"
			);
		}
		if (maxCapacity < 0) {
			throw new IllegalArgumentException(
				"maxCapacity cannot be negative"
			);
		}
		if (totalClassSections < 0) {
			throw new IllegalArgumentException(
				"totalClassSections cannot be negative"
			);
		}
		if (activeClassSections < 0) {
			throw new IllegalArgumentException(
				"activeClassSections cannot be negative"
			);
		}
		if (draftClassSections < 0) {
			throw new IllegalArgumentException(
				"draftClassSections cannot be negative"
			);
		}
		if (archivedClassSections < 0) {
			throw new IllegalArgumentException(
				"archivedClassSections cannot be negative"
			);
		}
	}

	public int upcomingCount() {
		return upcomingSchedules.size();
	}

	public int pendingCount() {
		return pendingApprovals
			.stream()
			.mapToInt(PendingApproval::pendingCount)
			.sum();
	}

	public long windowMinutes() {
		return occupiedMinutes + idleMinutes;
	}

	public double bookedShare() {
		long total = windowMinutes();
		return total == 0L ? 0.0 : (double) occupiedMinutes / total;
	}

	public double idleShare() {
		long total = windowMinutes();
		return total == 0L ? 0.0 : (double) idleMinutes / total;
	}

	/**
	 * Schedule items that still require confirmation from attendees or the viewer.
	 */
	public record PendingApproval(
		Schedule schedule,
		int pendingCount,
		boolean awaitingUserResponse
	) {
		public PendingApproval {
			Objects.requireNonNull(schedule, "schedule");
			if (pendingCount <= 0) {
				throw new IllegalArgumentException(
					"pendingCount must be positive"
				);
			}
		}
	}
}
