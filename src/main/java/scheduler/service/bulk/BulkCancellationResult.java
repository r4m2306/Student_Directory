package scheduler.service.bulk;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import scheduler.model.Schedule;

/**
 * Captures the outcome of a bulk cancellation request.
 */
public final class BulkCancellationResult {

	public enum SkippedReason {
		NOT_FOUND,
		NOT_MANAGEABLE,
	}

	private final List<Schedule> cancelled;
	private final Map<UUID, SkippedReason> skipped;

	public BulkCancellationResult(
		List<Schedule> cancelled,
		Map<UUID, SkippedReason> skipped
	) {
		Objects.requireNonNull(cancelled, "cancelled");
		Objects.requireNonNull(skipped, "skipped");
		this.cancelled = List.copyOf(cancelled);
		this.skipped = Collections.unmodifiableMap(
			new LinkedHashMap<>(skipped)
		);
	}

	public List<Schedule> cancelled() {
		return cancelled;
	}

	public Map<UUID, SkippedReason> skipped() {
		return skipped;
	}

	public boolean hasSkipped() {
		return !skipped.isEmpty();
	}
}
