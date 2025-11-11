package scheduler.notification;

/**
 * Classifies the kinds of notifications the system emits.
 */
public enum NotificationType {
	SCHEDULE_CREATED,
	SCHEDULE_UPDATED,
	SCHEDULE_CANCELLED,
	SCHEDULE_INVITATION,
	SCHEDULE_RSVP_RESPONSE,
	SCHEDULE_REMINDER,
}
