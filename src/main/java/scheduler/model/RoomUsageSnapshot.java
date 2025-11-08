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
	long totalBookingMinutes,
	int bookingCount,
	int maxConcurrentBookings,
	List<BookingSlice> bookingSlices
) {
	public RoomUsageSnapshot {
		Objects.requireNonNull(room, "room");
		Objects.requireNonNull(bookingSlices, "bookingSlices");
		bookingSlices = List.copyOf(bookingSlices);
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
			: (double) totalBookingMinutes / windowMinutes;
	}

	public boolean hasOverlaps() {
		return maxConcurrentBookings > 1;
	}

	/**
	 * Represents the portion of a booking that lies within the analysis window.
	 */
	public record BookingSlice(
		Booking booking,
		LocalDateTime sliceStart,
		LocalDateTime sliceEnd,
		boolean clippedStart,
		boolean clippedEnd
	) {
		public BookingSlice {
			Objects.requireNonNull(booking, "booking");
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
