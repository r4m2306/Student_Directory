package scheduler.notification;

import java.util.Objects;
import java.util.function.Function;
import scheduler.util.Logger;

/**
 * Simulates sending email notifications by logging the outbound message.
 */
public final class EmailNotificationChannel implements NotificationChannel {

	private static final Logger LOG = Logger.forClass(
		EmailNotificationChannel.class
	);

	private final Function<String, String> addressResolver;

	public EmailNotificationChannel() {
		this(username -> username + "@example.com");
	}

	public EmailNotificationChannel(Function<String, String> addressResolver) {
		this.addressResolver = Objects.requireNonNull(
			addressResolver,
			"addressResolver"
		);
	}

	@Override
	public String getName() {
		return "email";
	}

	@Override
	public void publish(NotificationMessage message) {
		Objects.requireNonNull(message, "message");
		String address = addressResolver.apply(message.getRecipient());
		LOG.info(
			"Email -> %s | %s | %s",
			address,
			message.getSubject(),
			message.getBody()
		);
	}
}
