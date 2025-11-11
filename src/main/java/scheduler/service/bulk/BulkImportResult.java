package scheduler.service.bulk;

import java.util.List;
import scheduler.model.Schedule;

/**
 * Captures the outcome of a bulk import attempt, including any issues found.
 */
public final class BulkImportResult {

	private final BulkScheduleIO.Format format;
	private final int processedRowCount;
	private final List<Schedule> createdSchedules;
	private final List<Issue> errors;
	private final List<Issue> warnings;

	public BulkImportResult(
		BulkScheduleIO.Format format,
		int processedRowCount,
		List<Schedule> createdSchedules,
		List<Issue> errors,
		List<Issue> warnings
	) {
		this.format = format;
		this.processedRowCount = Math.max(processedRowCount, 0);
		this.createdSchedules = List.copyOf(createdSchedules);
		this.errors = List.copyOf(errors);
		this.warnings = List.copyOf(warnings);
	}

	public BulkScheduleIO.Format format() {
		return format;
	}

	public int processedRowCount() {
		return processedRowCount;
	}

	public List<Schedule> createdSchedules() {
		return createdSchedules;
	}

	public List<Issue> errors() {
		return errors;
	}

	public List<Issue> warnings() {
		return warnings;
	}

	public int successCount() {
		return createdSchedules.size();
	}

	public int errorCount() {
		return errors.size();
	}

	public int warningCount() {
		return warnings.size();
	}

	public boolean hasErrors() {
		return !errors.isEmpty();
	}

	public boolean hasWarnings() {
		return !warnings.isEmpty();
	}

	/**
	 * Represents a validation issue detected while processing a specific row.
	 */
	public record Issue(int rowNumber, String message) {
		public Issue {
			if (rowNumber < 0) {
				throw new IllegalArgumentException(
					"rowNumber cannot be negative"
				);
			}
			message = message == null ? "" : message.trim();
		}
	}
}
