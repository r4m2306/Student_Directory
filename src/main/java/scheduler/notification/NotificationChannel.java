package scheduler.notification;

/**
 * Abstraction for delivering notifications to a particular medium.
 */
public interface NotificationChannel {
	String getName();

	void publish(NotificationMessage message);
}
