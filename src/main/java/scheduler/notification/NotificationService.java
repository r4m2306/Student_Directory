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
import scheduler.model.Booking;
import scheduler.model.Booking.AttendanceStatus;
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

	public void notifyBookingApproved(Booking booking, User actor) {
		Objects.requireNonNull(booking, "booking");
		String subject = String.format(
			Locale.ROOT,
			"Booking approved: %s",
			booking.getRoom().getName()
		);
		String body = String.format(
			Locale.ROOT,
			"Room %s reserved on %s -> %s. Approval by %s.",
			booking.getRoom().getName(),
			DATE_TIME_FORMAT.format(booking.getStart()),
			DATE_TIME_FORMAT.format(booking.getEnd()),
			actorName(actor)
		);
		deliver(
			NotificationType.BOOKING_APPROVED,
			booking,
			actor,
			subject,
			body
		);
	}

	public void notifyBookingUpdated(
		Booking booking,
		User actor,
		LocalDateTime previousStart,
		LocalDateTime previousEnd
	) {
		Objects.requireNonNull(booking, "booking");
		Objects.requireNonNull(previousStart, "previousStart");
		Objects.requireNonNull(previousEnd, "previousEnd");
		String subject = String.format(
			Locale.ROOT,
			"Booking updated: %s",
			booking.getRoom().getName()
		);
		String body = String.format(
			Locale.ROOT,
			"Updated by %s. Previous slot %s -> %s. New slot %s -> %s.",
			actorName(actor),
			DATE_TIME_FORMAT.format(previousStart),
			DATE_TIME_FORMAT.format(previousEnd),
			DATE_TIME_FORMAT.format(booking.getStart()),
			DATE_TIME_FORMAT.format(booking.getEnd())
		);
		deliver(
			NotificationType.BOOKING_UPDATED,
			booking,
			actor,
			subject,
			body
		);
	}

	public void notifyBookingCancelled(
		Booking booking,
		User actor,
		String reason
	) {
		Objects.requireNonNull(booking, "booking");
		String subject = String.format(
			Locale.ROOT,
			"Booking cancelled: %s",
			booking.getRoom().getName()
		);
		StringBuilder body = new StringBuilder();
		body.append(
			String.format(
				Locale.ROOT,
				"Cancelled by %s. Original slot %s -> %s.",
				actorName(actor),
				DATE_TIME_FORMAT.format(booking.getStart()),
				DATE_TIME_FORMAT.format(booking.getEnd())
			)
		);
		if (reason != null && !reason.isBlank()) {
			body.append(' ').append(reason.trim());
		}
		deliver(
			NotificationType.BOOKING_CANCELLED,
			booking,
			actor,
			subject,
			body.toString()
		);
	}

	public void notifyBookingInvitation(
		Booking booking,
		User actor,
		Set<String> invitees,
		boolean autoAccepted
	) {
		Objects.requireNonNull(booking, "booking");
		Objects.requireNonNull(invitees, "invitees");
		if (invitees.isEmpty()) {
			return;
		}
		String subject = String.format(
			Locale.ROOT,
			"Invitation: %s",
			booking.getRoom().getName()
		);
		String body = String.format(
			Locale.ROOT,
			"%s invited you to %s on %s -> %s.%s",
			actorName(actor),
			booking.getRoom().getName(),
			DATE_TIME_FORMAT.format(booking.getStart()),
			DATE_TIME_FORMAT.format(booking.getEnd()),
			autoAccepted
				? " You have been automatically marked as attending."
				: ""
		);
		deliver(
			NotificationType.BOOKING_INVITATION,
			booking,
			actor,
			subject,
			body,
			invitees
		);
	}

	public void notifyRsvpUpdate(
		Booking booking,
		String username,
		AttendanceStatus status,
		User actor
	) {
		Objects.requireNonNull(booking, "booking");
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
			"%s %s the booking for %s on %s -> %s.",
			username,
			status == AttendanceStatus.ACCEPTED
				? "accepted"
				: status == AttendanceStatus.DECLINED
					? "declined"
					: "is pending for",
			booking.getRoom().getName(),
			DATE_TIME_FORMAT.format(booking.getStart()),
			DATE_TIME_FORMAT.format(booking.getEnd())
		);
		Set<String> recipients = new LinkedHashSet<>();
		recipients.add(booking.getBookedBy());
		recipients.add(username);
		deliver(
			NotificationType.BOOKING_RSVP_RESPONSE,
			booking,
			actor,
			subject,
			body,
			recipients
		);
	}

	public void notifyBookingReminder(
		Booking booking,
		User actor,
		Set<String> recipients,
		String note
	) {
		Objects.requireNonNull(booking, "booking");
		Objects.requireNonNull(recipients, "recipients");
		if (recipients.isEmpty()) {
			return;
		}
		String subject = String.format(
			Locale.ROOT,
			"Reminder: %s at %s",
			booking.getRoom().getName(),
			DATE_TIME_FORMAT.format(booking.getStart())
		);
		StringBuilder body = new StringBuilder();
		body.append(
			String.format(
				Locale.ROOT,
				"Reminder from %s: %s -> %s.",
				actorName(actor),
				DATE_TIME_FORMAT.format(booking.getStart()),
				DATE_TIME_FORMAT.format(booking.getEnd())
			)
		);
		if (note != null && !note.isBlank()) {
			body.append(' ').append(note.trim());
		}
		deliver(
			NotificationType.BOOKING_REMINDER,
			booking,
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
		Booking booking,
		User actor,
		String subject,
		String body
	) {
		deliver(type, booking, actor, subject, body, null);
	}

	private void deliver(
		NotificationType type,
		Booking booking,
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
			? resolveRecipients(booking, actor)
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

	private Set<String> resolveRecipients(Booking booking, User actor) {
		Set<String> recipients = new LinkedHashSet<>();
		if (booking != null) {
			recipients.add(booking.getBookedBy());
			recipients.addAll(
				booking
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
