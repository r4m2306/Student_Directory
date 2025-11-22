package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Immutable audit trail record reflecting who changed what and when.
 */
public final class AuditLogEntry implements Serializable {

	@Serial
	private static final long serialVersionUID = 1L;

	/**
	 * Type of entity associated with the audit record.
	 */
	public enum TargetType {
		@Deprecated(forRemoval = true)
		BOOKING,
		SCHEDULE,
		USER,
		SEMESTER,
		CLASS_SECTION,
	}

	private final long id;
	private final TargetType targetType;
	private final String targetId;
	private final String action;
	private final String fieldName;
	private final String oldValue;
	private final String newValue;
	private final String actor;
	private final LocalDateTime occurredAt;

	private AuditLogEntry(
		long id,
		TargetType targetType,
		String targetId,
		String action,
		String fieldName,
		String oldValue,
		String newValue,
		String actor,
		LocalDateTime occurredAt
	) {
		this.id = id;
		this.targetType = Objects.requireNonNull(targetType, "targetType");
		this.targetId = Objects.requireNonNull(targetId, "targetId");
		this.action = Objects.requireNonNull(action, "action");
		this.fieldName = fieldName;
		this.oldValue = oldValue;
		this.newValue = newValue;
		this.actor = Objects.requireNonNull(actor, "actor");
		this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
	}

	public static AuditLogEntry newEntry(
		TargetType targetType,
		String targetId,
		String action,
		String fieldName,
		String oldValue,
		String newValue,
		String actor,
		LocalDateTime occurredAt
	) {
		return new AuditLogEntry(
			-1L,
			targetType,
			targetId,
			action,
			fieldName,
			oldValue,
			newValue,
			actor,
			occurredAt
		);
	}

	public AuditLogEntry withId(long id) {
		return new AuditLogEntry(
			id,
			targetType,
			targetId,
			action,
			fieldName,
			oldValue,
			newValue,
			actor,
			occurredAt
		);
	}

	public long getId() {
		return id;
	}

	public TargetType getTargetType() {
		return targetType;
	}

	public String getTargetId() {
		return targetId;
	}

	public String getAction() {
		return action;
	}

	public String getFieldName() {
		return fieldName;
	}

	public String getOldValue() {
		return oldValue;
	}

	public String getNewValue() {
		return newValue;
	}

	public String getActor() {
		return actor;
	}

	public LocalDateTime getOccurredAt() {
		return occurredAt;
	}
}
