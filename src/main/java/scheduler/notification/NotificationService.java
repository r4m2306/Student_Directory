package scheduler.notification;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import scheduler.model.Schedule;
import scheduler.model.Schedule.AttendanceStatus;
import scheduler.user.User;

/**
 * Coordinates outbound notifications across configured channels.
 */
public final class NotificationService {

	private static final DateTimeFormatter DATE_TIME_FORMAT =
		DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	private final List<NotificationChannel> channels;
	private final InAppNotificationChannel inAppChannel;

	public NotificationService(List<NotificationChannel> channels) {
		Objects.requireNonNull(channels, "channels");
		if (channels.isEmpty()) {
			throw new IllegalArgumentException(
				"At least one channel is required"
			);
		}
		this.channels = List.copyOf(channels);
		this.inAppChannel = channels
			.stream()
			.filter(InAppNotificationChannel.class::isInstance)
			.map(InAppNotificationChannel.class::cast)
			.findFirst()
			.orElse(null);
	}

	public static NotificationService createDefault() {
		InAppNotificationChannel inApp = new InAppNotificationChannel();
		List<NotificationChannel> defaults = new ArrayList<>();
		defaults.add(inApp);
		defaults.add(new EmailNotificationChannel());
		return new NotificationService(defaults);
	}

	public void notifyScheduleCreated(Schedule schedule, User actor) {
		Objects.requireNonNull(schedule, "schedule");
		String subject = String.format(
			Locale.ROOT,
			"Schedule approved: %s",
			schedule.getRoom().getName()
		);
		String body = String.format(
			Locale.ROOT,
			"Room %s reserved on %s -> %s. Approval by %s.",
			schedule.getRoom().getName(),
			DATE_TIME_FORMAT.format(schedule.getStart()),
			DATE_TIME_FORMAT.format(schedule.getEnd()),
			actorName(actor)
		);
		deliver(
			NotificationType.SCHEDULE_CREATED,
			schedule,
			actor,
			subject,
			body
		);
	}

	public void notifyScheduleUpdated(
		Schedule schedule,
		User actor,
		LocalDateTime previousStart,
		LocalDateTime previousEnd
	) {
		Objects.requireNonNull(schedule, "schedule");
		Objects.requireNonNull(previousStart, "previousStart");
		Objects.requireNonNull(previousEnd, "previousEnd");
		String subject = String.format(
			Locale.ROOT,
			"Schedule updated: %s",
			schedule.getRoom().getName()
		);
		String body = String.format(
			Locale.ROOT,
			"Updated by %s. Previous slot %s -> %s. New slot %s -> %s.",
			actorName(actor),
			DATE_TIME_FORMAT.format(previousStart),
			DATE_TIME_FORMAT.format(previousEnd),
			DATE_TIME_FORMAT.format(schedule.getStart()),
			DATE_TIME_FORMAT.format(schedule.getEnd())
		);
		deliver(
			NotificationType.SCHEDULE_UPDATED,
			schedule,
			actor,
			subject,
			body
		);
	}

	public void notifyScheduleCancelled(
		Schedule schedule,
		User actor,
		String reason
	) {
		Objects.requireNonNull(schedule, "schedule");
		String subject = String.format(
			Locale.ROOT,
			"Schedule cancelled: %s",
			schedule.getRoom().getName()
		);
		StringBuilder body = new StringBuilder();
		body.append(
			String.format(
				Locale.ROOT,
				"Cancelled by %s. Original slot %s -> %s.",
				actorName(actor),
				DATE_TIME_FORMAT.format(schedule.getStart()),
				DATE_TIME_FORMAT.format(schedule.getEnd())
			)
		);
		if (reason != null && !reason.isBlank()) {
			body.append(' ').append(reason.trim());
		}
		deliver(
			NotificationType.SCHEDULE_CANCELLED,
			schedule,
			actor,
			subject,
			body.toString()
		);
	}

	public void notifyScheduleInvitation(
		Schedule schedule,
		User actor,
		Set<String> invitees,
		boolean autoAccepted
	) {
		Objects.requireNonNull(schedule, "schedule");
		Objects.requireNonNull(invitees, "invitees");
		if (invitees.isEmpty()) {
			return;
		}
		String subject = String.format(
			Locale.ROOT,
			"Invitation: %s",
			schedule.getRoom().getName()
		);
		String body = String.format(
			Locale.ROOT,
			"%s invited you to %s on %s -> %s.%s",
			actorName(actor),
			schedule.getRoom().getName(),
			DATE_TIME_FORMAT.format(schedule.getStart()),
			DATE_TIME_FORMAT.format(schedule.getEnd()),
			autoAccepted
				? " You have been automatically marked as attending."
				: ""
		);
		deliver(
			NotificationType.SCHEDULE_INVITATION,
			schedule,
			actor,
			subject,
			body,
			invitees
		);
	}

	public void notifyScheduleRsvpUpdate(
		Schedule schedule,
		String username,
		AttendanceStatus status,
		User actor
	) {
		Objects.requireNonNull(schedule, "schedule");
		Objects.requireNonNull(username, "username");
		Objects.requireNonNull(status, "status");
		String subject = String.format(
			Locale.ROOT,
			"RSVP: %s %s",
			username,
			status.name().toLowerCase(Locale.ROOT)
		);
		String body = String.format(
			Locale.ROOT,
			"%s %s the schedule for %s on %s -> %s.",
			username,
			status == AttendanceStatus.ACCEPTED
				? "accepted"
				: status == AttendanceStatus.DECLINED
					? "declined"
					: "is pending for",
			schedule.getRoom().getName(),
			DATE_TIME_FORMAT.format(schedule.getStart()),
			DATE_TIME_FORMAT.format(schedule.getEnd())
		);
		Set<String> recipients = new LinkedHashSet<>();
		recipients.add(schedule.getBookedBy());
		recipients.add(username);
		deliver(
			NotificationType.SCHEDULE_RSVP_RESPONSE,
			schedule,
			actor,
			subject,
			body,
			recipients
		);
	}

	public void notifyScheduleReminder(
		Schedule schedule,
		User actor,
		Set<String> recipients,
		String note
	) {
		Objects.requireNonNull(schedule, "schedule");
		Objects.requireNonNull(recipients, "recipients");
		if (recipients.isEmpty()) {
			return;
		}
		String subject = String.format(
			Locale.ROOT,
			"Reminder: %s at %s",
			schedule.getRoom().getName(),
			DATE_TIME_FORMAT.format(schedule.getStart())
		);
		StringBuilder body = new StringBuilder();
		body.append(
			String.format(
				Locale.ROOT,
				"Reminder from %s: %s -> %s.",
				actorName(actor),
				DATE_TIME_FORMAT.format(schedule.getStart()),
				DATE_TIME_FORMAT.format(schedule.getEnd())
			)
		);
		if (note != null && !note.isBlank()) {
			body.append(' ').append(note.trim());
		}
		deliver(
			NotificationType.SCHEDULE_REMINDER,
			schedule,
			actor,
			subject,
			body.toString(),
			recipients
		);
	}

	public List<NotificationMessage> listInAppNotifications(String username) {
		if (inAppChannel == null) {
			return List.of();
		}
		return inAppChannel.listMessages(username);
	}

	public void clearInAppNotifications(String username) {
		if (inAppChannel == null) {
			return;
		}
		inAppChannel.clearMessages(username);
	}

	private void deliver(
		NotificationType type,
		Schedule schedule,
		User actor,
		String subject,
		String body
	) {
		deliver(type, schedule, actor, subject, body, null);
	}

	private void deliver(
		NotificationType type,
		Schedule schedule,
		User actor,
		String subject,
		String body,
		Set<String> explicitRecipients
	) {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(subject, "subject");
		Objects.requireNonNull(body, "body");
		String actorName = actorName(actor);
		LocalDateTime timestamp = LocalDateTime.now();
		Set<String> recipients = explicitRecipients == null ||
			explicitRecipients.isEmpty()
			? resolveRecipients(schedule, actor)
			: explicitRecipients;
		for (String recipient : recipients) {
			NotificationMessage message = new NotificationMessage(
				type,
				recipient,
				subject,
				body,
				actorName,
				timestamp
			);
			for (NotificationChannel channel : channels) {
				channel.publish(message);
			}
		}
	}

	private Set<String> resolveRecipients(Schedule schedule, User actor) {
		Set<String> recipients = new LinkedHashSet<>();
		if (schedule != null) {
			recipients.add(schedule.getBookedBy());
			recipients.addAll(
				schedule
					.getAttendees()
					.entrySet()
					.stream()
					.filter(
						entry ->
							entry.getValue().status() !=
							AttendanceStatus.DECLINED
					)
					.map(Map.Entry::getKey)
					.collect(Collectors.toCollection(LinkedHashSet::new))
			);
		}
		if (actor != null) {
			recipients.add(actor.getUsername());
		}
		return recipients;
	}

	private String actorName(User actor) {
		return actor == null ? "system" : actor.getUsername();
	}
}
