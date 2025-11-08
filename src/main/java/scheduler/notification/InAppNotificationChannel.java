package scheduler.notification;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores notifications for in-application display.
 */
public final class InAppNotificationChannel implements NotificationChannel {

	private final Map<String, Deque<NotificationMessage>> inboxes =
		new ConcurrentHashMap<>();
	private final int maxMessagesPerUser;

	public InAppNotificationChannel() {
		this(100);
	}

	public InAppNotificationChannel(int maxMessagesPerUser) {
		if (maxMessagesPerUser <= 0) {
			throw new IllegalArgumentException(
				"maxMessagesPerUser must be positive"
			);
		}
		this.maxMessagesPerUser = maxMessagesPerUser;
	}

	@Override
	public String getName() {
		return "in-app";
	}

	@Override
	public void publish(NotificationMessage message) {
		Objects.requireNonNull(message, "message");
		String key = normalize(message.getRecipient());
		Deque<NotificationMessage> queue = inboxes.computeIfAbsent(
			key,
			ignored -> new ArrayDeque<>(maxMessagesPerUser)
		);
		synchronized (queue) {
			queue.addFirst(message);
			while (queue.size() > maxMessagesPerUser) {
				queue.removeLast();
			}
		}
	}

	public List<NotificationMessage> listMessages(String username) {
		Objects.requireNonNull(username, "username");
		Deque<NotificationMessage> queue = inboxes.get(normalize(username));
		if (queue == null) {
			return List.of();
		}
		synchronized (queue) {
			return new ArrayList<>(queue);
		}
	}

	public void clearMessages(String username) {
		Objects.requireNonNull(username, "username");
		Deque<NotificationMessage> queue = inboxes.get(normalize(username));
		if (queue == null) {
			return;
		}
		synchronized (queue) {
			queue.clear();
		}
	}

	private String normalize(String username) {
		return username.toLowerCase(Locale.ROOT);
	}
}
