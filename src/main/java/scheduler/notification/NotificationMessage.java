package scheduler.notification;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable notification payload delivered to one recipient.
 */
public final class NotificationMessage {

	private final UUID id;
	private final NotificationType type;
	private final String recipient;
	private final String subject;
	private final String body;
	private final String actor;
	private final LocalDateTime createdAt;

	public NotificationMessage(
		NotificationType type,
		String recipient,
		String subject,
		String body,
		String actor,
		LocalDateTime createdAt
	) {
		this(
			UUID.randomUUID(),
			type,
			recipient,
			subject,
			body,
			actor,
			createdAt
		);
	}

	public NotificationMessage(
		UUID id,
		NotificationType type,
		String recipient,
		String subject,
		String body,
		String actor,
		LocalDateTime createdAt
	) {
		this.id = Objects.requireNonNull(id, "id");
		this.type = Objects.requireNonNull(type, "type");
		this.recipient = Objects.requireNonNull(recipient, "recipient");
		this.subject = Objects.requireNonNull(subject, "subject");
		this.body = Objects.requireNonNull(body, "body");
		this.actor = Objects.requireNonNull(actor, "actor");
		this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
	}

	public UUID getId() {
		return id;
	}

	public NotificationType getType() {
		return type;
	}

	public String getRecipient() {
		return recipient;
	}

	public String getSubject() {
		return subject;
	}

	public String getBody() {
		return body;
	}

	public String getActor() {
		return actor;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
}
