package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents an academic semester with a defined start/end window.
 */
public final class Semester implements Serializable {

	@Serial
	private static final long serialVersionUID = 1L;

	public enum Status {
		PLANNED,
		ACTIVE,
		CLOSED,
	}

	private final UUID id;
	private final String code;
	private final String name;
	private final LocalDate startDate;
	private final LocalDate endDate;
	private final Status status;

	private Semester(
		UUID id,
		String code,
		String name,
		LocalDate startDate,
		LocalDate endDate,
		Status status
	) {
		this.id = Objects.requireNonNull(id, "id");
		this.code = Objects.requireNonNull(code, "code");
		this.name = Objects.requireNonNull(name, "name");
		this.startDate = Objects.requireNonNull(startDate, "startDate");
		this.endDate = Objects.requireNonNull(endDate, "endDate");
		if (endDate.isBefore(startDate)) {
			throw new IllegalArgumentException(
				"Semester end date must be after start date"
			);
		}
		this.status = Objects.requireNonNull(status, "status");
	}

	public static Semester create(
		String code,
		String name,
		LocalDate startDate,
		LocalDate endDate,
		Status status
	) {
		return new Semester(
			UUID.randomUUID(),
			code,
			name,
			startDate,
			endDate,
			status
		);
	}

	public static Semester restore(
		UUID id,
		String code,
		String name,
		LocalDate startDate,
		LocalDate endDate,
		Status status
	) {
		return new Semester(id, code, name, startDate, endDate, status);
	}

	public UUID getId() {
		return id;
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public Status getStatus() {
		return status;
	}

	public Semester withStatus(Status newStatus) {
		return new Semester(id, code, name, startDate, endDate, newStatus);
	}

	@Override
	public String toString() {
		return name + " (" + code + ")";
	}
}
