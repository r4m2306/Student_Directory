package scheduler.service;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import scheduler.Role;
import scheduler.model.AttendanceSnapshot;
import scheduler.model.AuditLogEntry;
import scheduler.model.Booking;
import scheduler.model.Booking.Attendance;
import scheduler.model.Booking.AttendanceStatus;
import scheduler.model.ConflictResolutionSuggestion;
import scheduler.model.Room;
import scheduler.model.RoomUsageSnapshot;
import scheduler.model.TimeSlot;
import scheduler.notification.NotificationMessage;
import scheduler.notification.NotificationService;
import scheduler.service.bulk.BulkCancellationResult;
import scheduler.service.bulk.BulkImportResult;
import scheduler.service.bulk.BulkScheduleIO;
import scheduler.user.Admin;
import scheduler.user.Guest;
import scheduler.user.Member;
import scheduler.user.Scheduler;
import scheduler.user.User;
import scheduler.util.ConflictChecker;

/**
 * Coordinates operations on users, rooms, and bookings while enforcing permissions.
 */
public final class SchedulerSystem {

	private final Database fileManager;
	private final List<User> users;
	private final List<Room> rooms;
	private final List<Booking> bookings;
	private final List<AuditLogEntry> auditEntries;
	private final NotificationService notificationService;

	private static final DateTimeFormatter BULK_DATE_TIME_FORMAT =
		DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	private static final List<String> ROOM_HEADER_KEYS = List.of(
		"room",
		"roomname"
	);
	private static final List<String> START_HEADER_KEYS = List.of(
		"start",
		"starttime",
		"startdatetime",
		"begin"
	);
	private static final List<String> END_HEADER_KEYS = List.of(
		"end",
		"endtime",
		"finish",
		"stop",
		"enddatetime"
	);
	private static final List<String> BOOKED_BY_HEADER_KEYS = List.of(
		"bookedby",
		"booked_by",
		"bookedfor",
		"owner",
		"user",
		"username"
	);

	private static final int DASHBOARD_UPCOMING_LIMIT = 5;
	private static final int DASHBOARD_PENDING_LIMIT = 8;
	private static final Field USER_PASSWORD_FIELD = initPasswordField();

	public SchedulerSystem(Database fileManager) {
		this(fileManager, NotificationService.createDefault());
	}

	public SchedulerSystem(
		Database fileManager,
		NotificationService notificationService
	) {
		this.fileManager = Objects.requireNonNull(fileManager, "fileManager");
		this.notificationService = Objects.requireNonNull(
			notificationService,
			"notificationService"
		);
		this.users = new ArrayList<>(fileManager.loadUsers());
		this.rooms = new ArrayList<>(fileManager.loadRooms());
		this.bookings = new ArrayList<>(fileManager.loadBookings());
		this.auditEntries = new ArrayList<>(fileManager.loadAuditLog());
		ensureDefaultAdmin();
	}

	public Optional<User> authenticate(String username, String password) {
		return users
			.stream()
			.filter(user -> user.getUsername().equalsIgnoreCase(username))
			.filter(user -> user.verifyPassword(password))
			.findFirst();
	}

	public User createUser(
		User actingUser,
		String username,
		String password,
		Role role
	) {
		requirePermission(actingUser, Role::canManageUsers, "create users");
		ensureUniqueUsername(username);
		User newcomer = instantiateUser(role, username, password);
		users.add(newcomer);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.USER,
			newcomer.getUsername(),
			"CREATE",
			"role",
			null,
			newcomer.getRole().name()
		);
		return newcomer;
	}

	public User registerGuest(String username, String password) {
		String sanitizedUsername = Objects.requireNonNull(
			username,
			"username"
		).trim();
		if (sanitizedUsername.isEmpty()) {
			throw new IllegalArgumentException("Username is required");
		}
		Objects.requireNonNull(password, "password");
		if (password.isEmpty()) {
			throw new IllegalArgumentException("Password is required");
		}
		ensureUniqueUsername(sanitizedUsername);
		User newcomer = instantiateUser(
			Role.GUEST,
			sanitizedUsername,
			password
		);
		users.add(newcomer);
		persist();
		recordAudit(
			null,
			AuditLogEntry.TargetType.USER,
			newcomer.getUsername(),
			"REGISTER",
			"role",
			null,
			newcomer.getRole().name()
		);
		return newcomer;
	}

	public User updateUserRole(User actingUser, String username, Role newRole) {
		requirePermission(
			actingUser,
			Role::canManageUsers,
			"update user roles"
		);
		Objects.requireNonNull(username, "username");
		Objects.requireNonNull(newRole, "newRole");
		User target = findUser(username).orElseThrow(() ->
			new IllegalArgumentException("User not found: " + username)
		);
		Role previousRole = target.getRole();
		if (previousRole == newRole) {
			return target;
		}
		if (
			previousRole == Role.ADMIN &&
			newRole != Role.ADMIN &&
			countAdmins() == 1
		) {
			throw new IllegalStateException(
				"Cannot demote the last admin user"
			);
		}
		String password = revealPassword(target);
		User updated = instantiateUser(newRole, target.getUsername(), password);
		int index = users.indexOf(target);
		if (index >= 0) {
			users.set(index, updated);
		} else {
			users.removeIf(user ->
				user.getUsername().equalsIgnoreCase(target.getUsername())
			);
			users.add(updated);
		}
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.USER,
			updated.getUsername(),
			"UPDATE",
			"role",
			previousRole.name(),
			newRole.name()
		);
		return updated;
	}

	public void deleteUser(User actingUser, String username) {
		requirePermission(actingUser, Role::canManageUsers, "delete users");
		User target = findUser(username).orElseThrow(() ->
			new IllegalArgumentException("User not found: " + username)
		);
		if (target.getRole() == Role.ADMIN && countAdmins() == 1) {
			throw new IllegalStateException(
				"Cannot remove the last admin user"
			);
		}
		String targetId = target.getUsername();
		String previousRole = target.getRole().name();
		users.remove(target);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.USER,
			targetId,
			"DELETE",
			"role",
			previousRole,
			null
		);
	}

	public List<User> listUsers(User actingUser) {
		requirePermission(
			actingUser,
			role -> role.canManageUsers() || role == Role.SCHEDULER,
			"view users"
		);
		return Collections.unmodifiableList(users);
	}

	public Room createRoom(
		User actingUser,
		String name,
		int capacity,
		String description
	) {
		requirePermission(actingUser, Role::canManageRooms, "create rooms");
		ensureRoomNameUnique(name);
		Room room = new Room(name, capacity, description);
		rooms.add(room);
		persist();
		return room;
	}

	public Room updateRoom(
		User actingUser,
		String name,
		int capacity,
		String description
	) {
		requirePermission(actingUser, Role::canManageRooms, "update rooms");
		Room room = getRoomByName(name);
		room.setCapacity(capacity);
		room.setDescription(description);
		persist();
		return room;
	}

	public void deleteRoom(User actingUser, String name) {
		requirePermission(actingUser, Role::canManageRooms, "delete rooms");
		Room room = getRoomByName(name);
		boolean inUse = bookings
			.stream()
			.anyMatch(booking ->
				booking.getRoom().getName().equalsIgnoreCase(name)
			);
		if (inUse) {
			throw new IllegalStateException("Cannot delete room with bookings");
		}
		rooms.remove(room);
		persist();
	}

	public List<Room> listRooms() {
		return Collections.unmodifiableList(rooms);
	}

	public Booking createBooking(
		User actingUser,
		String roomName,
		LocalDateTime start,
		LocalDateTime end
	) {
		requireBookingCreationPermission(actingUser);
		Room room = getRoomByName(roomName);
		ensureNoConflict(room, start, end, null);
		Booking booking = createBookingInternal(
			room,
			start,
			end,
			actingUser.getUsername()
		);
		bookings.add(booking);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.BOOKING,
			booking.getId().toString(),
			"CREATE",
			"booking",
			null,
			describeBooking(booking)
		);
		notificationService.notifyBookingApproved(booking, actingUser);
		return booking;
	}

	public List<Booking> createBookings(
		User actingUser,
		String roomName,
		List<TimeSlot> slots
	) {
		requireBookingCreationPermission(actingUser);
		Objects.requireNonNull(slots, "slots");
		if (slots.isEmpty()) {
			throw new IllegalArgumentException(
				"At least one time slot is required"
			);
		}
		Room room = getRoomByName(roomName);
		List<Booking> newBookings = new ArrayList<>();
		for (TimeSlot slot : slots) {
			ensureNoConflict(room, slot.start(), slot.end(), null);
			newBookings.add(
				createBookingInternal(
					room,
					slot.start(),
					slot.end(),
					actingUser.getUsername()
				)
			);
		}
		bookings.addAll(newBookings);
		persist();
		for (Booking booking : newBookings) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.BOOKING,
				booking.getId().toString(),
				"CREATE",
				"booking",
				null,
				describeBooking(booking)
			);
			notificationService.notifyBookingApproved(booking, actingUser);
		}
		return List.copyOf(newBookings);
	}

	public List<Booking> listBookings(User actingUser) {
		if (
			actingUser.getRole().canManageAllBookings() ||
			actingUser.getRole() == Role.GUEST
		) {
			return Collections.unmodifiableList(bookings);
		}
		return Collections.unmodifiableList(
			bookings
				.stream()
				.filter(booking -> booking.isOwnedBy(actingUser.getUsername()))
				.toList()
		);
	}

	public List<AttendanceSnapshot> listBookingAttendees(
		User actingUser,
		UUID bookingId
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Booking booking = findBooking(bookingId);
		if (!canViewAttendees(actingUser, booking)) {
			throw new SecurityException(
				"Cannot view attendees for this booking"
			);
		}
		Comparator<AttendanceSnapshot> comparator = Comparator.comparing(
			(AttendanceSnapshot snap) -> !snap.owner()
		)
			.thenComparingInt(snap -> attendancePriority(snap.status()))
			.thenComparing(snap -> snap.username().toLowerCase(Locale.ROOT));
		return booking
			.getAttendees()
			.entrySet()
			.stream()
			.map(entry ->
				new AttendanceSnapshot(
					entry.getKey(),
					entry.getValue().status(),
					entry.getValue().respondedAt(),
					booking.isOwnedBy(entry.getKey())
				)
			)
			.sorted(comparator)
			.toList();
	}

	public void inviteAttendees(
		User actingUser,
		UUID bookingId,
		List<String> usernames,
		boolean autoAccept
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Objects.requireNonNull(usernames, "usernames");
		Booking booking = findBooking(bookingId);
		ensureBookingManagement(actingUser, booking);
		LinkedHashSet<String> invited = new LinkedHashSet<>();
		for (String raw : usernames) {
			if (raw == null) {
				continue;
			}
			String candidate = raw.trim();
			if (candidate.isEmpty()) {
				continue;
			}
			User invitee = findUser(candidate).orElseThrow(() ->
				new IllegalArgumentException("User not found: " + candidate)
			);
			String username = invitee.getUsername();
			if (booking.isAttendee(username)) {
				continue;
			}
			AttendanceStatus status = autoAccept
				? AttendanceStatus.ACCEPTED
				: AttendanceStatus.PENDING;
			LocalDateTime respondedAt = autoAccept ? LocalDateTime.now() : null;
			booking.setAttendance(username, status, respondedAt);
			invited.add(username);
		}
		if (invited.isEmpty()) {
			return;
		}
		persist();
		for (String invitee : invited) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.BOOKING,
				bookingId.toString(),
				"INVITE",
				invitee,
				null,
				autoAccept
					? AttendanceStatus.ACCEPTED.name()
					: AttendanceStatus.PENDING.name()
			);
		}
		notificationService.notifyBookingInvitation(
			booking,
			actingUser,
			invited,
			autoAccept
		);
	}

	public void respondToInvitation(
		User actingUser,
		UUID bookingId,
		AttendanceStatus status
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Objects.requireNonNull(status, "status");
		Booking booking = findBooking(bookingId);
		String username = actingUser.getUsername();
		if (!booking.isAttendee(username)) {
			throw new SecurityException("You are not invited to this booking");
		}
		AttendanceStatus previous = booking.getAttendanceStatus(username);
		if (previous == status) {
			return;
		}
		booking.setAttendance(username, status, LocalDateTime.now());
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.BOOKING,
			bookingId.toString(),
			"RSVP",
			username,
			previous == null ? null : previous.name(),
			status.name()
		);
		notificationService.notifyRsvpUpdate(
			booking,
			username,
			status,
			actingUser
		);
	}

	public void sendBookingReminder(
		User actingUser,
		UUID bookingId,
		boolean includePending,
		String note
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Booking booking = findBooking(bookingId);
		ensureBookingManagement(actingUser, booking);
		LinkedHashSet<String> recipients = new LinkedHashSet<>();
		for (Map.Entry<String, Attendance> entry : booking
			.getAttendees()
			.entrySet()) {
			AttendanceStatus status = entry.getValue().status();
			if (
				status == AttendanceStatus.ACCEPTED ||
				(includePending && status == AttendanceStatus.PENDING)
			) {
				recipients.add(entry.getKey());
			}
		}
		if (recipients.isEmpty()) {
			throw new IllegalStateException("No attendees to remind");
		}
		notificationService.notifyBookingReminder(
			booking,
			actingUser,
			recipients,
			note
		);
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.BOOKING,
			bookingId.toString(),
			"REMINDER",
			includePending ? "ACCEPTED,PENDING" : "ACCEPTED",
			null,
			String.join(",", recipients)
		);
	}

	public List<AuditLogEntry> getAuditHistoryForBooking(
		User actingUser,
		UUID bookingId
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Optional<Booking> match = bookings
			.stream()
			.filter(b -> b.getId().equals(bookingId))
			.findFirst();
		if (match.isPresent()) {
			ensureBookingAccess(actingUser, match.get());
		} else if (!actingUser.getRole().canManageAllBookings()) {
			throw new SecurityException(
				"Cannot view history for booking " + bookingId
			);
		}
		String target = bookingId.toString();
		return auditEntries
			.stream()
			.filter(
				entry ->
					entry.getTargetType() == AuditLogEntry.TargetType.BOOKING
			)
			.filter(entry -> entry.getTargetId().equalsIgnoreCase(target))
			.toList();
	}

	public List<AuditLogEntry> getAuditHistoryForUser(
		User actingUser,
		String username
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(username, "username");
		boolean canView =
			actingUser.getRole().canManageUsers() ||
			actingUser.getUsername().equalsIgnoreCase(username);
		if (!canView) {
			throw new SecurityException("Cannot view user audit history");
		}
		String target = username;
		return auditEntries
			.stream()
			.filter(
				entry -> entry.getTargetType() == AuditLogEntry.TargetType.USER
			)
			.filter(entry -> entry.getTargetId().equalsIgnoreCase(target))
			.toList();
	}

	public List<NotificationMessage> listNotifications(User actingUser) {
		Objects.requireNonNull(actingUser, "actingUser");
		return notificationService.listInAppNotifications(
			actingUser.getUsername()
		);
	}

	public List<RoomUsageSnapshot> summarizeRoomUsage(
		User actingUser,
		LocalDate startDate,
		LocalDate endDate,
		LocalTime windowStart,
		LocalTime windowEnd
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(startDate, "startDate");
		Objects.requireNonNull(endDate, "endDate");
		Objects.requireNonNull(windowStart, "windowStart");
		Objects.requireNonNull(windowEnd, "windowEnd");
		if (endDate.isBefore(startDate)) {
			throw new IllegalArgumentException(
				"End date cannot be before start date"
			);
		}
		if (!windowStart.isBefore(windowEnd)) {
			throw new IllegalArgumentException(
				"Start time must be before end time"
			);
		}
		LocalDateTime rangeStart = LocalDateTime.of(startDate, windowStart);
		LocalDateTime rangeEnd = LocalDateTime.of(endDate, windowEnd);
		if (!rangeStart.isBefore(rangeEnd)) {
			throw new IllegalArgumentException(
				"Selected window must span a positive duration"
			);
		}
		long windowMinutes = Duration.between(rangeStart, rangeEnd).toMinutes();
		List<Booking> accessible = listBookings(actingUser);
		List<RoomUsageSnapshot> snapshots = new ArrayList<>();
		for (Room room : rooms) {
			List<RoomUsageSnapshot.BookingSlice> slices = new ArrayList<>();
			for (Booking booking : accessible) {
				if (
					!booking
						.getRoom()
						.getName()
						.equalsIgnoreCase(room.getName())
				) {
					continue;
				}
				if (!booking.getEnd().isAfter(rangeStart)) {
					continue;
				}
				if (!booking.getStart().isBefore(rangeEnd)) {
					continue;
				}
				LocalDateTime sliceStart = booking
						.getStart()
						.isBefore(rangeStart)
					? rangeStart
					: booking.getStart();
				LocalDateTime sliceEnd = booking.getEnd().isAfter(rangeEnd)
					? rangeEnd
					: booking.getEnd();
				if (!sliceStart.isBefore(sliceEnd)) {
					continue;
				}
				boolean clippedStart = booking.getStart().isBefore(sliceStart);
				boolean clippedEnd = booking.getEnd().isAfter(sliceEnd);
				RoomUsageSnapshot.BookingSlice slice =
					new RoomUsageSnapshot.BookingSlice(
						booking,
						sliceStart,
						sliceEnd,
						clippedStart,
						clippedEnd
					);
				slices.add(slice);
			}
			slices.sort(
				Comparator.comparing(RoomUsageSnapshot.BookingSlice::sliceStart)
			);
			long totalMinutes = 0L;
			long occupiedMinutes = 0L;
			LocalDateTime blockStart = null;
			LocalDateTime blockEnd = null;
			List<TimelineEvent> events = new ArrayList<>();
			for (RoomUsageSnapshot.BookingSlice slice : slices) {
				long sliceMinutes = slice.sliceMinutes();
				if (sliceMinutes <= 0) {
					continue;
				}
				totalMinutes += sliceMinutes;
				events.add(new TimelineEvent(slice.sliceStart(), +1));
				events.add(new TimelineEvent(slice.sliceEnd(), -1));
				if (blockStart == null) {
					blockStart = slice.sliceStart();
					blockEnd = slice.sliceEnd();
					continue;
				}
				if (!slice.sliceStart().isAfter(blockEnd)) {
					if (slice.sliceEnd().isAfter(blockEnd)) {
						blockEnd = slice.sliceEnd();
					}
					continue;
				}
				occupiedMinutes += Duration.between(
					blockStart,
					blockEnd
				).toMinutes();
				blockStart = slice.sliceStart();
				blockEnd = slice.sliceEnd();
			}
			if (blockStart != null && blockEnd != null) {
				occupiedMinutes += Duration.between(
					blockStart,
					blockEnd
				).toMinutes();
			}
			events.sort(
				Comparator.comparing(TimelineEvent::moment).thenComparingInt(
					TimelineEvent::delta
				)
			);
			int concurrent = 0;
			int peakConcurrent = 0;
			for (TimelineEvent event : events) {
				concurrent += event.delta();
				if (concurrent > peakConcurrent) {
					peakConcurrent = concurrent;
				}
			}
			snapshots.add(
				new RoomUsageSnapshot(
					room,
					windowMinutes,
					occupiedMinutes,
					totalMinutes,
					slices.size(),
					peakConcurrent,
					slices
				)
			);
		}
		return snapshots;
	}

	public DashboardMetrics getDashboardMetrics(User actingUser) {
		Objects.requireNonNull(actingUser, "actingUser");
		LocalDate rangeStart = LocalDate.now();
		LocalDate rangeEnd = rangeStart.plusDays(6);
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime horizon = now.plusDays(7);
		List<Booking> accessible = new ArrayList<>(listBookings(actingUser));
		Set<UUID> seen = accessible
			.stream()
			.map(Booking::getId)
			.collect(Collectors.toCollection(LinkedHashSet::new));
		String username = actingUser.getUsername();
		if (
			!actingUser.getRole().canManageAllBookings() &&
			actingUser.getRole() != Role.GUEST
		) {
			for (Booking booking : bookings) {
				if (booking.isAttendee(username) && seen.add(booking.getId())) {
					accessible.add(booking);
				}
			}
		}
		List<Booking> upcoming = accessible
			.stream()
			.filter(booking -> !booking.getStart().isBefore(now))
			.filter(booking -> booking.getStart().isBefore(horizon))
			.sorted(Comparator.comparing(Booking::getStart))
			.limit(DASHBOARD_UPCOMING_LIMIT)
			.toList();
		List<DashboardMetrics.PendingApproval> pendingApprovals =
			new ArrayList<>();
		for (Booking booking : accessible) {
			if (!booking.getEnd().isAfter(now)) {
				continue;
			}
			if (booking.getStart().isAfter(horizon)) {
				continue;
			}
			Booking.Attendance attendance = booking.getAttendance(username);
			if (
				attendance != null &&
				attendance.status() == AttendanceStatus.PENDING
			) {
				pendingApprovals.add(
					new DashboardMetrics.PendingApproval(booking, 1, true)
				);
			}
			boolean canManageBooking =
				actingUser.getRole().canManageAllBookings() ||
				booking.isOwnedBy(username);
			if (!canManageBooking) {
				continue;
			}
			int pendingOthers = (int) booking
				.getAttendees()
				.entrySet()
				.stream()
				.filter(
					entry ->
						entry.getValue().status() == AttendanceStatus.PENDING
				)
				.filter(entry -> !entry.getKey().equalsIgnoreCase(username))
				.count();
			if (pendingOthers > 0) {
				pendingApprovals.add(
					new DashboardMetrics.PendingApproval(
						booking,
						pendingOthers,
						false
					)
				);
			}
		}
		pendingApprovals.sort(
			Comparator.comparing(pa -> pa.booking().getStart())
		);
		if (pendingApprovals.size() > DASHBOARD_PENDING_LIMIT) {
			pendingApprovals = new ArrayList<>(
				pendingApprovals.subList(0, DASHBOARD_PENDING_LIMIT)
			);
		}
		LocalTime windowStart = LocalTime.MIDNIGHT;
		LocalTime windowEnd = LocalTime.of(23, 59);
		List<RoomUsageSnapshot> usageSnapshots = summarizeRoomUsage(
			actingUser,
			rangeStart,
			rangeEnd,
			windowStart,
			windowEnd
		);
		List<RoomUsageSnapshot> filteredUsage = usageSnapshots;
		if (
			!actingUser.getRole().canManageAllBookings() &&
			actingUser.getRole() != Role.GUEST
		) {
			filteredUsage = usageSnapshots
				.stream()
				.filter(snapshot -> snapshot.bookingCount() > 0)
				.toList();
		}
		long occupiedMinutes = filteredUsage
			.stream()
			.mapToLong(RoomUsageSnapshot::occupiedMinutes)
			.sum();
		long idleMinutes = filteredUsage
			.stream()
			.mapToLong(RoomUsageSnapshot::idleMinutes)
			.sum();
		double averageUtilization = filteredUsage.isEmpty()
			? 0.0
			: filteredUsage
				.stream()
				.mapToDouble(RoomUsageSnapshot::utilizationFraction)
				.average()
				.orElse(0.0);
		int totalUsers = users.size();
		int totalRooms = rooms.size();
		int schedulesToday = (int) bookings
			.stream()
			.filter(booking ->
				booking.getStart().toLocalDate().equals(rangeStart)
			)
			.count();
		int currentCapacity = bookings
			.stream()
			.filter(booking -> !booking.getStart().isAfter(now))
			.filter(booking -> booking.getEnd().isAfter(now))
			.mapToInt(booking -> booking.getRoom().getCapacity())
			.sum();
		int maxCapacity = rooms.stream().mapToInt(Room::getCapacity).sum();
		int schedulesCreatedToday = (int) auditEntries
			.stream()
			.filter(
				entry ->
					entry.getTargetType() == AuditLogEntry.TargetType.BOOKING
			)
			.filter(entry -> "CREATE".equalsIgnoreCase(entry.getAction()))
			.filter(entry ->
				entry.getOccurredAt().toLocalDate().equals(rangeStart)
			)
			.count();
		return new DashboardMetrics(
			rangeStart,
			rangeEnd,
			upcoming,
			pendingApprovals,
			Math.max(occupiedMinutes, 0L),
			Math.max(idleMinutes, 0L),
			averageUtilization,
			totalUsers,
			totalRooms,
			schedulesToday,
			schedulesCreatedToday,
			Math.max(currentCapacity, 0),
			Math.max(maxCapacity, 0)
		);
	}

	public void clearNotifications(User actingUser) {
		Objects.requireNonNull(actingUser, "actingUser");
		notificationService.clearInAppNotifications(actingUser.getUsername());
	}

	public int exportBookings(User actingUser, Path targetFile)
		throws IOException {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(targetFile, "targetFile");
		List<Booking> accessible = listBookings(actingUser);
		List<String> headers = List.of("Room", "Start", "End", "BookedBy");
		List<List<String>> rows = accessible
			.stream()
			.map(booking ->
				List.of(
					booking.getRoom().getName(),
					booking.getStart().format(BULK_DATE_TIME_FORMAT),
					booking.getEnd().format(BULK_DATE_TIME_FORMAT),
					booking.getBookedBy()
				)
			)
			.toList();
		BulkScheduleIO.write(targetFile, headers, rows);
		return accessible.size();
	}

	public BulkImportResult importBookings(User actingUser, Path sourceFile)
		throws IOException {
		requireBookingCreationPermission(actingUser);
		Objects.requireNonNull(sourceFile, "sourceFile");
		BulkScheduleIO.Table table = BulkScheduleIO.read(sourceFile);
		List<BulkImportResult.Issue> errors = new ArrayList<>();
		List<BulkImportResult.Issue> warnings = new ArrayList<>();
		if (table.headers().isEmpty()) {
			errors.add(new BulkImportResult.Issue(0, "Missing header row"));
			return new BulkImportResult(
				table.format(),
				0,
				List.of(),
				errors,
				warnings
			);
		}
		LinkedHashMap<String, Integer> headerIndex = indexHeaders(
			table.headers()
		);
		Integer roomColumn = resolveColumn(headerIndex, ROOM_HEADER_KEYS);
		Integer startColumn = resolveColumn(headerIndex, START_HEADER_KEYS);
		Integer endColumn = resolveColumn(headerIndex, END_HEADER_KEYS);
		Integer bookedByColumn = resolveColumn(
			headerIndex,
			BOOKED_BY_HEADER_KEYS
		);
		if (roomColumn == null || startColumn == null || endColumn == null) {
			errors.add(
				new BulkImportResult.Issue(
					0,
					"Required columns not found. Expecting room, start, and end headers"
				)
			);
			return new BulkImportResult(
				table.format(),
				0,
				List.of(),
				errors,
				warnings
			);
		}
		if (bookedByColumn == null) {
			warnings.add(
				new BulkImportResult.Issue(
					0,
					"No booked-by column found; new bookings will be assigned to " +
					actingUser.getUsername()
				)
			);
		}
		List<Booking> staged = new ArrayList<>();
		for (BulkScheduleIO.Row row : table.rows()) {
			int rowNumber = row.rowNumber();
			String roomName = valueAt(row.values(), roomColumn);
			if (roomName.isBlank()) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Room name is required"
					)
				);
				continue;
			}
			Room room;
			try {
				room = getRoomByName(roomName);
			} catch (IllegalArgumentException ex) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Unknown room: " + roomName
					)
				);
				continue;
			}
			String startText = valueAt(row.values(), startColumn);
			LocalDateTime start;
			try {
				start = LocalDateTime.parse(startText, BULK_DATE_TIME_FORMAT);
			} catch (DateTimeParseException ex) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Invalid start time: " + startText
					)
				);
				continue;
			}
			String endText = valueAt(row.values(), endColumn);
			LocalDateTime end;
			try {
				end = LocalDateTime.parse(endText, BULK_DATE_TIME_FORMAT);
			} catch (DateTimeParseException ex) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Invalid end time: " + endText
					)
				);
				continue;
			}
			if (!start.isBefore(end)) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Start time must be before end time"
					)
				);
				continue;
			}
			String owner = bookedByColumn == null
				? actingUser.getUsername()
				: valueAt(row.values(), bookedByColumn);
			if (bookedByColumn != null && owner.isBlank()) {
				owner = actingUser.getUsername();
				warnings.add(
					new BulkImportResult.Issue(
						rowNumber,
						"BookedBy empty; defaulting to " + owner
					)
				);
			}
			Optional<User> ownerUser = findUser(owner);
			if (ownerUser.isEmpty()) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Unknown user: " + owner
					)
				);
				continue;
			}
			User userForBooking = ownerUser.get();
			boolean canAssignOthers = actingUser
				.getRole()
				.canManageAllBookings();
			if (
				!canAssignOthers &&
				!userForBooking
					.getUsername()
					.equalsIgnoreCase(actingUser.getUsername())
			) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Cannot assign bookings to user " +
						owner +
						" without elevated permissions"
					)
				);
				continue;
			}
			if (
				ConflictChecker.findConflict(
					bookings,
					room,
					start,
					end,
					null
				).isPresent()
			) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Conflicts with an existing booking"
					)
				);
				continue;
			}
			if (
				ConflictChecker.findConflict(
					staged,
					room,
					start,
					end,
					null
				).isPresent()
			) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Conflicts with another imported booking"
					)
				);
				continue;
			}
			Booking booking = createBookingInternal(
				room,
				start,
				end,
				userForBooking.getUsername()
			);
			staged.add(booking);
		}
		if (!staged.isEmpty()) {
			bookings.addAll(staged);
			persist();
			for (Booking booking : staged) {
				recordAudit(
					actingUser,
					AuditLogEntry.TargetType.BOOKING,
					booking.getId().toString(),
					"CREATE",
					"booking",
					null,
					describeBooking(booking)
				);
				notificationService.notifyBookingApproved(booking, actingUser);
			}
		}
		return new BulkImportResult(
			table.format(),
			table.rows().size(),
			List.copyOf(staged),
			errors,
			warnings
		);
	}

	public void cancelBooking(User actingUser, UUID bookingId) {
		Booking booking = findBooking(bookingId);
		ensureBookingAccess(actingUser, booking);
		String previousState = describeBooking(booking);
		bookings.remove(booking);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.BOOKING,
			bookingId.toString(),
			"DELETE",
			"booking",
			previousState,
			null
		);
		notificationService.notifyBookingCancelled(booking, actingUser, null);
	}

	public BulkCancellationResult cancelBookings(
		User actingUser,
		List<UUID> bookingIds
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingIds, "bookingIds");
		LinkedHashSet<UUID> uniqueIds = new LinkedHashSet<>();
		for (UUID id : bookingIds) {
			if (id != null) {
				uniqueIds.add(id);
			}
		}
		List<Booking> toCancel = new ArrayList<>();
		LinkedHashMap<UUID, BulkCancellationResult.SkippedReason> skipped =
			new LinkedHashMap<>();
		LinkedHashMap<UUID, String> previousStates = new LinkedHashMap<>();
		for (UUID id : uniqueIds) {
			Booking booking = bookings
				.stream()
				.filter(candidate -> candidate.getId().equals(id))
				.findFirst()
				.orElse(null);
			if (booking == null) {
				skipped.put(id, BulkCancellationResult.SkippedReason.NOT_FOUND);
				continue;
			}
			try {
				ensureBookingAccess(actingUser, booking);
			} catch (SecurityException ignored) {
				skipped.put(
					id,
					BulkCancellationResult.SkippedReason.NOT_MANAGEABLE
				);
				continue;
			}
			toCancel.add(booking);
			previousStates.put(id, describeBooking(booking));
		}
		if (!toCancel.isEmpty()) {
			bookings.removeAll(toCancel);
			persist();
			for (Booking booking : toCancel) {
				UUID id = booking.getId();
				recordAudit(
					actingUser,
					AuditLogEntry.TargetType.BOOKING,
					id.toString(),
					"DELETE",
					"booking",
					previousStates.get(id),
					null
				);
				notificationService.notifyBookingCancelled(
					booking,
					actingUser,
					null
				);
			}
		}
		return new BulkCancellationResult(List.copyOf(toCancel), skipped);
	}

	public Booking updateBooking(
		User actingUser,
		UUID bookingId,
		LocalDateTime start,
		LocalDateTime end
	) {
		Booking booking = findBooking(bookingId);
		ensureBookingAccess(actingUser, booking);
		ensureNoConflict(booking.getRoom(), start, end, booking.getId());
		LocalDateTime previousStart = booking.getStart();
		LocalDateTime previousEnd = booking.getEnd();
		boolean startChanged = !previousStart.equals(start);
		boolean endChanged = !previousEnd.equals(end);
		booking.setStart(start);
		booking.setEnd(end);
		persist();
		if (startChanged) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.BOOKING,
				bookingId.toString(),
				"UPDATE",
				"start",
				previousStart.toString(),
				start.toString()
			);
		}
		if (endChanged) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.BOOKING,
				bookingId.toString(),
				"UPDATE",
				"end",
				previousEnd.toString(),
				end.toString()
			);
		}
		if (startChanged || endChanged) {
			notificationService.notifyBookingUpdated(
				booking,
				actingUser,
				previousStart,
				previousEnd
			);
		}
		return booking;
	}

	public List<TimeSlot> generateRecurringSlots(
		LocalDate startDate,
		LocalDate endDate,
		LocalTime startTime,
		LocalTime endTime,
		Set<DayOfWeek> daysOfWeek
	) {
		Objects.requireNonNull(startDate, "startDate");
		Objects.requireNonNull(endDate, "endDate");
		Objects.requireNonNull(startTime, "startTime");
		Objects.requireNonNull(endTime, "endTime");
		Objects.requireNonNull(daysOfWeek, "daysOfWeek");
		if (!startTime.isBefore(endTime)) {
			throw new IllegalArgumentException(
				"Start time must be before end time"
			);
		}
		if (endDate.isBefore(startDate)) {
			throw new IllegalArgumentException(
				"End date cannot be before start date"
			);
		}
		if (daysOfWeek.isEmpty()) {
			throw new IllegalArgumentException(
				"At least one day of week must be selected"
			);
		}
		List<TimeSlot> slots = new ArrayList<>();
		LocalDate cursor = startDate;
		while (!cursor.isAfter(endDate)) {
			if (daysOfWeek.contains(cursor.getDayOfWeek())) {
				LocalDateTime slotStart = cursor.atTime(startTime);
				LocalDateTime slotEnd = cursor.atTime(endTime);
				slots.add(new TimeSlot(slotStart, slotEnd));
			}
			cursor = cursor.plusDays(1);
		}
		if (slots.isEmpty()) {
			throw new IllegalArgumentException(
				"No slots generated; check selected days and date range"
			);
		}
		return Collections.unmodifiableList(slots);
	}

	public List<Booking> findConflicts(
		String roomName,
		List<TimeSlot> slots,
		UUID excludeId
	) {
		Objects.requireNonNull(slots, "slots");
		Room room = getRoomByName(roomName);
		Set<Booking> conflicts = new LinkedHashSet<>();
		for (TimeSlot slot : slots) {
			conflicts.addAll(
				ConflictChecker.findConflicts(
					bookings,
					room,
					slot.start(),
					slot.end(),
					excludeId
				)
			);
		}
		return List.copyOf(conflicts);
	}

	public List<ConflictResolutionSuggestion> suggestAlternatives(
		String roomName,
		LocalDateTime start,
		LocalDateTime end,
		UUID excludeId
	) {
		Objects.requireNonNull(roomName, "roomName");
		Objects.requireNonNull(start, "start");
		Objects.requireNonNull(end, "end");
		if (!start.isBefore(end)) {
			throw new IllegalArgumentException("Start must be before end");
		}
		Room requestedRoom = getRoomByName(roomName);
		Set<ConflictResolutionSuggestion> suggestions = new LinkedHashSet<>();
		for (Room candidate : rooms) {
			boolean sameRoom = candidate
				.getName()
				.equalsIgnoreCase(requestedRoom.getName());
			if (sameRoom) {
				continue;
			}
			boolean available = ConflictChecker.findConflict(
				bookings,
				candidate,
				start,
				end,
				excludeId
			).isEmpty();
			if (available) {
				suggestions.add(
					new ConflictResolutionSuggestion(
						ConflictResolutionSuggestion.Type.ALTERNATE_ROOM,
						candidate.getName(),
						start,
						end,
						"Use a different room at the requested time"
					)
				);
			}
		}
		findPreviousAvailableSlot(
			requestedRoom,
			start,
			end,
			excludeId
		).ifPresent(slot ->
			suggestions.add(
				new ConflictResolutionSuggestion(
					ConflictResolutionSuggestion.Type.ADJUST_TIME,
					requestedRoom.getName(),
					slot.start(),
					slot.end(),
					"Move earlier in the same room"
				)
			)
		);
		findNextAvailableSlot(requestedRoom, start, end, excludeId).ifPresent(
			slot ->
				suggestions.add(
					new ConflictResolutionSuggestion(
						ConflictResolutionSuggestion.Type.ADJUST_TIME,
						requestedRoom.getName(),
						slot.start(),
						slot.end(),
						"Move later in the same room"
					)
				)
		);
		return suggestions
			.stream()
			.sorted(Comparator.comparing(ConflictResolutionSuggestion::start))
			.limit(6)
			.toList();
	}

	public boolean canOverwriteBookings(
		User actingUser,
		List<Booking> conflicts
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(conflicts, "conflicts");
		if (conflicts.isEmpty()) {
			return false;
		}
		return conflicts
			.stream()
			.allMatch(conflict -> canAccessBooking(actingUser, conflict));
	}

	public void overwriteBookings(User actingUser, List<Booking> conflicts) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(conflicts, "conflicts");
		if (conflicts.isEmpty()) {
			return;
		}
		for (Booking conflict : conflicts) {
			ensureBookingAccess(actingUser, conflict);
		}
		Set<UUID> conflictIds = conflicts
			.stream()
			.map(Booking::getId)
			.collect(Collectors.toSet());
		boolean removed = bookings.removeIf(booking ->
			conflictIds.contains(booking.getId())
		);
		if (removed) {
			persist();
			for (Booking conflict : conflicts) {
				recordAudit(
					actingUser,
					AuditLogEntry.TargetType.BOOKING,
					conflict.getId().toString(),
					"DELETE",
					"booking",
					describeBooking(conflict),
					null
				);
				notificationService.notifyBookingCancelled(
					conflict,
					actingUser,
					"Removed during overwrite"
				);
			}
		}
	}

	private LinkedHashMap<String, Integer> indexHeaders(List<String> headers) {
		LinkedHashMap<String, Integer> index = new LinkedHashMap<>();
		for (int i = 0; i < headers.size(); i++) {
			String header = headers.get(i);
			if (header == null) {
				continue;
			}
			String key = normalizeHeaderKey(header);
			index.putIfAbsent(key, i);
		}
		return index;
	}

	private Integer resolveColumn(
		LinkedHashMap<String, Integer> headerIndex,
		List<String> candidates
	) {
		for (String candidate : candidates) {
			Integer idx = headerIndex.get(normalizeHeaderKey(candidate));
			if (idx != null) {
				return idx;
			}
		}
		return null;
	}

	private static String normalizeHeaderKey(String header) {
		if (header == null) {
			return "";
		}
		StringBuilder normalized = new StringBuilder(header.length());
		for (int i = 0; i < header.length(); i++) {
			char ch = header.charAt(i);
			if (Character.isLetterOrDigit(ch)) {
				normalized.append(Character.toLowerCase(ch));
			}
		}
		return normalized.toString();
	}

	private String valueAt(List<String> values, Integer index) {
		if (index == null || index < 0 || index >= values.size()) {
			return "";
		}
		String value = values.get(index);
		return value == null ? "" : value.trim();
	}

	private void ensureDefaultAdmin() {
		boolean hasAdmin = users
			.stream()
			.anyMatch(user -> user.getRole() == Role.ADMIN);
		if (!hasAdmin) {
			users.add(new Admin("admin", "admin"));
			persist();
		}
	}

	private void ensureUniqueUsername(String username) {
		if (findUser(username).isPresent()) {
			throw new IllegalArgumentException(
				"Username already exists: " + username
			);
		}
	}

	private void ensureRoomNameUnique(String name) {
		boolean exists = rooms
			.stream()
			.anyMatch(room -> room.getName().equalsIgnoreCase(name));
		if (exists) {
			throw new IllegalArgumentException("Room already exists: " + name);
		}
	}

	private Room getRoomByName(String name) {
		return rooms
			.stream()
			.filter(room -> room.getName().equalsIgnoreCase(name))
			.findFirst()
			.orElseThrow(() ->
				new IllegalArgumentException("Room not found: " + name)
			);
	}

	private Booking findBooking(UUID id) {
		return bookings
			.stream()
			.filter(b -> b.getId().equals(id))
			.findFirst()
			.orElseThrow(() ->
				new IllegalArgumentException("Booking not found: " + id)
			);
	}

	private Optional<User> findUser(String username) {
		return users
			.stream()
			.filter(user -> user.getUsername().equalsIgnoreCase(username))
			.findFirst();
	}

	private int countAdmins() {
		return (int) users
			.stream()
			.filter(user -> user.getRole() == Role.ADMIN)
			.count();
	}

	private void persist() {
		fileManager.persistAll(users, rooms, bookings);
	}

	private void ensureNoConflict(
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		UUID excludeId
	) {
		ConflictChecker.findConflict(
			bookings,
			room,
			start,
			end,
			excludeId
		).ifPresent(conflict -> {
			throw new IllegalStateException(
				"Requested slot conflicts with booking " + conflict.getId()
			);
		});
	}

	private Booking createBookingInternal(
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		String username
	) {
		return new Booking(room, start, end, username);
	}

	private Optional<TimeSlot> findNextAvailableSlot(
		Room room,
		LocalDateTime desiredStart,
		LocalDateTime desiredEnd,
		UUID excludeId
	) {
		Duration duration = Duration.between(desiredStart, desiredEnd);
		if (duration.isZero() || duration.isNegative()) {
			return Optional.empty();
		}
		List<Booking> roomBookings = getRoomBookings(room, excludeId);
		LocalDateTime candidateStart = desiredStart;
		for (Booking booking : roomBookings) {
			if (!booking.getEnd().isAfter(candidateStart)) {
				continue;
			}
			LocalDateTime candidateEnd = candidateStart.plus(duration);
			if (!candidateEnd.isAfter(booking.getStart())) {
				return Optional.of(new TimeSlot(candidateStart, candidateEnd));
			}
			candidateStart = booking.getEnd();
		}
		return Optional.of(
			new TimeSlot(candidateStart, candidateStart.plus(duration))
		);
	}

	private Optional<TimeSlot> findPreviousAvailableSlot(
		Room room,
		LocalDateTime desiredStart,
		LocalDateTime desiredEnd,
		UUID excludeId
	) {
		Duration duration = Duration.between(desiredStart, desiredEnd);
		if (duration.isZero() || duration.isNegative()) {
			return Optional.empty();
		}
		List<Booking> roomBookings = getRoomBookings(room, excludeId);
		LocalDateTime candidateEnd = desiredStart;
		for (int index = roomBookings.size() - 1; index >= 0; index--) {
			Booking booking = roomBookings.get(index);
			if (!booking.getStart().isBefore(candidateEnd)) {
				continue;
			}
			LocalDateTime candidateStart = candidateEnd.minus(duration);
			if (!candidateStart.isBefore(booking.getEnd())) {
				return Optional.of(new TimeSlot(candidateStart, candidateEnd));
			}
			candidateEnd = booking.getStart();
		}
		return Optional.of(
			new TimeSlot(candidateEnd.minus(duration), candidateEnd)
		);
	}

	private List<Booking> getRoomBookings(Room room, UUID excludeId) {
		return bookings
			.stream()
			.filter(booking ->
				booking.getRoom().getName().equalsIgnoreCase(room.getName())
			)
			.filter(
				booking ->
					excludeId == null || !booking.getId().equals(excludeId)
			)
			.sorted(Comparator.comparing(Booking::getStart))
			.toList();
	}

	private boolean canViewAttendees(User actingUser, Booking booking) {
		return (
			actingUser.getRole().canManageAllBookings() ||
			booking.isOwnedBy(actingUser.getUsername()) ||
			booking.isAttendee(actingUser.getUsername())
		);
	}

	private void ensureBookingManagement(User actingUser, Booking booking) {
		if (
			actingUser.getRole().canManageAllBookings() ||
			booking.isOwnedBy(actingUser.getUsername())
		) {
			return;
		}
		throw new SecurityException("Cannot modify attendees for this booking");
	}

	private int attendancePriority(AttendanceStatus status) {
		return switch (status) {
			case ACCEPTED -> 0;
			case PENDING -> 1;
			case DECLINED -> 2;
		};
	}

	private void recordAudit(
		User actor,
		AuditLogEntry.TargetType targetType,
		String targetId,
		String action,
		String fieldName,
		String oldValue,
		String newValue
	) {
		Objects.requireNonNull(targetType, "targetType");
		Objects.requireNonNull(targetId, "targetId");
		Objects.requireNonNull(action, "action");
		String actorName = actor == null ? "system" : actor.getUsername();
		AuditLogEntry entry = AuditLogEntry.newEntry(
			targetType,
			targetId,
			action,
			fieldName,
			oldValue,
			newValue,
			actorName,
			LocalDateTime.now()
		);
		AuditLogEntry persisted = fileManager.appendAuditEntry(entry);
		auditEntries.add(0, persisted);
	}

	private String describeBooking(Booking booking) {
		return (
			booking.getRoom().getName() +
			" | " +
			booking.getStart() +
			" -> " +
			booking.getEnd() +
			" | " +
			booking.getBookedBy()
		);
	}

	private void requirePermission(
		User actingUser,
		java.util.function.Predicate<Role> predicate,
		String action
	) {
		if (actingUser == null || !predicate.test(actingUser.getRole())) {
			throw new SecurityException(
				"Insufficient permissions to " + action
			);
		}
	}

	private void requireBookingCreationPermission(User actingUser) {
		if (actingUser == null) {
			throw new SecurityException("User must be logged in");
		}
		Role role = actingUser.getRole();
		if (role == Role.GUEST) {
			throw new SecurityException("Guests cannot create bookings");
		}
	}

	private void ensureBookingAccess(User actingUser, Booking booking) {
		if (actingUser.getRole().canManageAllBookings()) {
			return;
		}
		if (!booking.isOwnedBy(actingUser.getUsername())) {
			throw new SecurityException(
				"Cannot modify bookings for other users"
			);
		}
	}

	private boolean canAccessBooking(User actingUser, Booking booking) {
		try {
			ensureBookingAccess(actingUser, booking);
			return true;
		} catch (SecurityException ex) {
			return false;
		}
	}

	private User instantiateUser(Role role, String username, String password) {
		return switch (role) {
			case ADMIN -> new Admin(username, password);
			case SCHEDULER -> new Scheduler(username, password);
			case MEMBER -> new Member(username, password);
			case GUEST -> new Guest(username, password);
		};
	}

	private static Field initPasswordField() {
		try {
			Field field = User.class.getDeclaredField("password");
			field.setAccessible(true);
			return field;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(
				"Unable to access user password field",
				e
			);
		}
	}

	private String revealPassword(User user) {
		try {
			return (String) USER_PASSWORD_FIELD.get(user);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException("Unable to read user password", e);
		}
	}

	private record TimelineEvent(LocalDateTime moment, int delta) {}
}
