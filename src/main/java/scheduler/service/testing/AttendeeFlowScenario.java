package scheduler.service.testing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import scheduler.Role;
import scheduler.model.AttendanceSnapshot;
import scheduler.model.Booking;
import scheduler.model.Booking.AttendanceStatus;
import scheduler.notification.NotificationChannel;
import scheduler.notification.NotificationMessage;
import scheduler.notification.NotificationService;
import scheduler.notification.NotificationType;
import scheduler.persistence.FileManager;
import scheduler.service.SchedulerSystem;
import scheduler.user.User;

/**
 * Minimal executable scenario that exercises the attendee invitation, RSVP, and reminder workflow.
 * <p>
 * The class uses a temporary SQLite database under <code>build/test-data</code> and prints diagnostic
 * output to STDOUT. It throws {@link IllegalStateException} when any verification fails so callers can
 * rely on the process exit code; run via {@code java -cp "out;lib/sqlite-jdbc.jar" scheduler.service.testing.AttendeeFlowScenario}.
 */
public final class AttendeeFlowScenario {

	public static void main(String[] args) throws Exception {
		runScenario();
		System.out.println("Attendee flow scenario passed.");
	}

	public static void runScenario() throws Exception {
		Path baseDir = Path.of("build", "test-data");
		Files.createDirectories(baseDir);
		Path tempDir = Files.createTempDirectory(baseDir, "attendee-flow-");
		CapturingChannel channel = new CapturingChannel();
		NotificationService notificationService = new NotificationService(
			List.of(channel)
		);
		scheduler.service.testing.AttendeeFlowScenario.Cleanup cleanup = null;
		try {
			FileManager fileManager = new FileManager(tempDir);
			SchedulerSystem system = new SchedulerSystem(
				fileManager,
				notificationService
			);
			cleanup = Cleanup.of(tempDir);
			User admin = system.authenticate("admin", "admin").orElseThrow();

			User owner = system.createUser(admin, "owner", "pw", Role.MEMBER);
			User attendee = system.createUser(
				admin,
				"attendee",
				"pw",
				Role.MEMBER
			);
			system.createRoom(admin, "Lab", 16, "Computer Lab");

			LocalDateTime start = LocalDateTime.now()
				.plusDays(1)
				.truncatedTo(ChronoUnit.HOURS);
			LocalDateTime end = start.plusHours(2);
			Booking booking = system.createBooking(owner, "Lab", start, end);

			system.inviteAttendees(
				owner,
				booking.getId(),
				List.of(attendee.getUsername()),
				false
			);
			assertAttendance(
				system,
				booking.getId(),
				attendee.getUsername(),
				AttendanceStatus.PENDING
			);
			assertLatestNotification(
				channel,
				NotificationType.BOOKING_INVITATION,
				attendee.getUsername()
			);

			system.respondToInvitation(
				attendee,
				booking.getId(),
				AttendanceStatus.ACCEPTED
			);
			assertAttendance(
				system,
				booking.getId(),
				attendee.getUsername(),
				AttendanceStatus.ACCEPTED
			);
			assertLatestNotification(
				channel,
				NotificationType.BOOKING_RSVP_RESPONSE,
				attendee.getUsername()
			);

			system.sendBookingReminder(
				owner,
				booking.getId(),
				false,
				"Bring laptop"
			);
			assertLatestNotification(
				channel,
				NotificationType.BOOKING_REMINDER,
				attendee.getUsername()
			);

			List<AttendanceSnapshot> snapshots = system.listBookingAttendees(
				owner,
				booking.getId()
			);
			boolean ownerFound = false;
			boolean attendeeFound = false;
			for (AttendanceSnapshot snapshot : snapshots) {
				if (snapshot.owner()) {
					ownerFound = true;
				}
				if (
					snapshot.username().equalsIgnoreCase(attendee.getUsername())
				) {
					attendeeFound = true;
					if (snapshot.status() != AttendanceStatus.ACCEPTED) {
						throw new IllegalStateException(
							"Expected attendee to be accepted in snapshot"
						);
					}
				}
			}
			if (!ownerFound || !attendeeFound) {
				throw new IllegalStateException(
					"Snapshot output missing expected attendees"
				);
			}
		} finally {
			if (cleanup != null) {
				cleanup.close();
			}
		}
	}

	private static void assertAttendance(
		SchedulerSystem system,
		UUID bookingId,
		String username,
		AttendanceStatus expected
	) {
		AttendanceStatus actual = system
			.listBookingAttendees(
				system.authenticate("admin", "admin").orElseThrow(),
				bookingId
			)
			.stream()
			.filter(snapshot -> snapshot.username().equalsIgnoreCase(username))
			.map(AttendanceSnapshot::status)
			.findFirst()
			.orElseThrow(() ->
				new IllegalStateException("Missing attendee " + username)
			);
		if (actual != expected) {
			throw new IllegalStateException(
				String.format(
					Locale.ROOT,
					"Expected %s for %s but found %s",
					expected,
					username,
					actual
				)
			);
		}
	}

	private static void assertLatestNotification(
		CapturingChannel channel,
		NotificationType expectedType,
		String expectedRecipient
	) {
		NotificationMessage message = channel.peekLast();
		if (message == null) {
			throw new IllegalStateException("No notification captured");
		}
		if (message.getType() != expectedType) {
			throw new IllegalStateException(
				String.format(
					Locale.ROOT,
					"Expected notification %s but found %s",
					expectedType,
					message.getType()
				)
			);
		}
		if (!message.getRecipient().equalsIgnoreCase(expectedRecipient)) {
			throw new IllegalStateException(
				String.format(
					Locale.ROOT,
					"Expected notification for %s but found %s",
					expectedRecipient,
					message.getRecipient()
				)
			);
		}
	}

	private AttendeeFlowScenario() {}

	private static final class CapturingChannel implements NotificationChannel {

		private final List<NotificationMessage> messages = new ArrayList<>();

		@Override
		public String getName() {
			return "capture";
		}

		@Override
		public void publish(NotificationMessage message) {
			messages.add(Objects.requireNonNull(message));
		}

		NotificationMessage peekLast() {
			return messages.isEmpty()
				? null
				: messages.get(messages.size() - 1);
		}
	}

	private record Cleanup(Path root) implements AutoCloseable {
		static Cleanup of(Path root) {
			return new Cleanup(root.toAbsolutePath());
		}

		@Override
		public void close() throws IOException {
			if (root == null) {
				return;
			}
			if (!Files.exists(root)) {
				return;
			}
			Files.walk(root)
				.sorted((a, b) -> b.compareTo(a))
				.forEach(path -> {
					try {
						Files.deleteIfExists(path);
					} catch (IOException ignored) {}
				});
		}
	}
}
