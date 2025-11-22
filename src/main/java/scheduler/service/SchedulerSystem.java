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
import java.util.Collection;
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
import scheduler.model.ClassSection;
import scheduler.model.ConflictResolutionSuggestion;
import scheduler.model.RecurrenceRule;
import scheduler.model.Room;
import scheduler.model.RoomUsageSnapshot;
import scheduler.model.Schedule;
import scheduler.model.Schedule.Attendance;
import scheduler.model.Schedule.AttendanceStatus;
import scheduler.model.Semester;
import scheduler.model.TimeSlot;
import scheduler.notification.NotificationMessage;
import scheduler.notification.NotificationService;
import scheduler.service.bulk.BulkCancellationResult;
import scheduler.service.bulk.BulkImportResult;
import scheduler.service.bulk.BulkScheduleIO;
import scheduler.user.Admin;
import scheduler.user.Student;
import scheduler.user.Teacher;
import scheduler.user.User;
import scheduler.util.ConflictChecker;

/**
 * Coordinates operations on users, rooms, and schedules while enforcing permissions.
 */
public final class SchedulerSystem {

	private final Database fileManager;
	private final List<User> users;
	private final List<Room> rooms;
	private final List<Semester> semesters;
	private final List<ClassSection> classSections;
	private final List<Schedule> schedules;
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
	private static final List<String> SCHEDULED_BY_HEADER_KEYS = List.of(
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
		this.semesters = new ArrayList<>(fileManager.loadSemesters());
		this.classSections = new ArrayList<>(
			fileManager.loadClassSections(this.semesters)
		);
		this.schedules = new ArrayList<>(fileManager.loadSchedules());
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

	public User registerStudent(String username, String password) {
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
			Role.STUDENT,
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
		requirePermission(actingUser, Role::canManageUsers, "view users");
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
		boolean inUse = schedules
			.stream()
			.anyMatch(schedule ->
				schedule.getRoom().getName().equalsIgnoreCase(name)
			);
		if (inUse) {
			throw new IllegalStateException(
				"Cannot delete room with schedules"
			);
		}
		rooms.remove(room);
		persist();
	}

	public List<Room> listRooms() {
		return Collections.unmodifiableList(rooms);
	}

	public List<Semester> listSemesters(User actingUser) {
		Objects.requireNonNull(actingUser, "actingUser");
		if (!actingUser.getRole().canViewSchedules()) {
			throw new SecurityException("Cannot view semesters");
		}
		return Collections.unmodifiableList(semesters);
	}

	public Semester createSemester(
		User actingUser,
		String code,
		String name,
		LocalDate startDate,
		LocalDate endDate,
		Semester.Status status
	) {
		requirePermission(actingUser, Role::canManageRooms, "create semesters");
		Objects.requireNonNull(startDate, "startDate");
		Objects.requireNonNull(endDate, "endDate");
		Semester.Status desiredStatus = Objects.requireNonNull(
			status,
			"status"
		);
		String normalizedCode = normalizeCode(code, "code");
		String normalizedName = normalizeDisplayName(name, "name");
		ensureSemesterCodeUnique(normalizedCode, null);
		Semester semester = Semester.create(
			normalizedCode,
			normalizedName,
			startDate,
			endDate,
			desiredStatus
		);
		semesters.add(semester);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.SEMESTER,
			semester.getId().toString(),
			"CREATE",
			"code",
			null,
			normalizedCode
		);
		return semester;
	}

	public Semester updateSemester(
		User actingUser,
		UUID semesterId,
		String code,
		String name,
		LocalDate startDate,
		LocalDate endDate,
		Semester.Status status
	) {
		requirePermission(actingUser, Role::canManageRooms, "update semesters");
		Objects.requireNonNull(semesterId, "semesterId");
		Objects.requireNonNull(startDate, "startDate");
		Objects.requireNonNull(endDate, "endDate");
		Semester.Status desiredStatus = Objects.requireNonNull(
			status,
			"status"
		);
		Semester existing = getSemester(semesterId);
		String normalizedCode = normalizeCode(code, "code");
		String normalizedName = normalizeDisplayName(name, "name");
		if (!existing.getCode().equalsIgnoreCase(normalizedCode)) {
			ensureSemesterCodeUnique(normalizedCode, semesterId);
		}
		Semester updated = Semester.restore(
			existing.getId(),
			normalizedCode,
			normalizedName,
			startDate,
			endDate,
			desiredStatus
		);
		replaceSemester(updated);
		persist();
		recordSemesterChanges(actingUser, existing, updated);
		return updated;
	}

	public void deleteSemester(User actingUser, UUID semesterId) {
		requirePermission(actingUser, Role::canManageRooms, "delete semesters");
		Objects.requireNonNull(semesterId, "semesterId");
		Semester semester = getSemester(semesterId);
		boolean hasSections = classSections
			.stream()
			.anyMatch(section -> section.getSemesterId().equals(semesterId));
		if (hasSections) {
			throw new IllegalStateException(
				"Cannot delete semester with existing class sections"
			);
		}
		semesters.remove(semester);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.SEMESTER,
			semesterId.toString(),
			"DELETE",
			"code",
			semester.getCode(),
			null
		);
	}

	public List<ClassSection> listClassSections(
		User actingUser,
		UUID semesterId
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		if (!actingUser.getRole().canViewSchedules()) {
			throw new SecurityException("Cannot view class sections");
		}
		if (semesterId == null) {
			return Collections.unmodifiableList(classSections);
		}
		List<ClassSection> filtered = classSections
			.stream()
			.filter(section -> section.getSemesterId().equals(semesterId))
			.toList();
		return Collections.unmodifiableList(filtered);
	}

	public ClassSection createClassSection(
		User actingUser,
		UUID semesterId,
		String name,
		String adviserUsername,
		List<String> studentUsernames
	) {
		requirePermission(
			actingUser,
			Role::canManageRooms,
			"create class sections"
		);
		Objects.requireNonNull(semesterId, "semesterId");
		Semester semester = getSemester(semesterId);
		ensureSemesterAcceptsChanges(semester);
		String sanitizedName = normalizeDisplayName(name, "name");
		String normalizedAdviser = normalizeDisplayName(
			Objects.requireNonNull(adviserUsername, "adviserUsername"),
			"adviserUsername"
		);
		User adviser = findUser(normalizedAdviser).orElseThrow(() ->
			new IllegalArgumentException("User not found: " + normalizedAdviser)
		);
		if (
			adviser.getRole() != Role.TEACHER && adviser.getRole() != Role.ADMIN
		) {
			throw new IllegalArgumentException(
				"Only teaching staff or administrators may advise a class section"
			);
		}
		ClassSection section = ClassSection.create(
			semester.getId(),
			sanitizedName,
			adviser.getUsername()
		);
		List<String> sanitizedStudents = sanitizeStudentList(studentUsernames);
		if (!sanitizedStudents.isEmpty()) {
			section = section.replaceStudents(sanitizedStudents);
		}
		classSections.add(section);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.CLASS_SECTION,
			section.getId().toString(),
			"CREATE",
			"name",
			null,
			sanitizedName
		);
		return section;
	}

	public ClassSection updateClassSection(
		User actingUser,
		UUID sectionId,
		String name,
		String adviserUsername,
		List<String> studentUsernames
	) {
		requirePermission(
			actingUser,
			Role::canManageRooms,
			"update class sections"
		);
		Objects.requireNonNull(sectionId, "sectionId");
		ClassSection existing = getClassSection(sectionId);
		Semester semester = getSemester(existing.getSemesterId());
		ensureSemesterAcceptsChanges(semester);
		ClassSection updated = existing;
		if (name != null) {
			String sanitizedName = normalizeDisplayName(name, "name");
			if (!sanitizedName.equals(existing.getName())) {
				updated = updated.rename(sanitizedName);
			}
		}
		if (adviserUsername != null) {
			String normalizedAdviser = normalizeDisplayName(
				adviserUsername,
				"adviserUsername"
			);
			User adviser = findUser(normalizedAdviser).orElseThrow(() ->
				new IllegalArgumentException(
					"User not found: " + normalizedAdviser
				)
			);
			if (
				adviser.getRole() != Role.TEACHER &&
				adviser.getRole() != Role.ADMIN
			) {
				throw new IllegalArgumentException(
					"Only teaching staff or administrators may advise a class section"
				);
			}
			if (
				!adviser
					.getUsername()
					.equalsIgnoreCase(updated.getAdviserUsername())
			) {
				updated = updated.reassignAdviser(adviser.getUsername());
			}
		}
		if (studentUsernames != null) {
			List<String> sanitizedStudents = sanitizeStudentList(
				studentUsernames
			);
			updated = updated.replaceStudents(sanitizedStudents);
		}
		if (updated == existing) {
			return existing;
		}
		replaceClassSection(updated);
		persist();
		recordClassSectionUpdates(actingUser, existing, updated);
		return updated;
	}

	public void deleteClassSection(User actingUser, UUID sectionId) {
		requirePermission(
			actingUser,
			Role::canManageRooms,
			"delete class sections"
		);
		Objects.requireNonNull(sectionId, "sectionId");
		ClassSection existing = getClassSection(sectionId);
		classSections.remove(existing);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.CLASS_SECTION,
			sectionId.toString(),
			"DELETE",
			"name",
			existing.getName(),
			null
		);
	}

	public ClassSection enrollStudentInClassSection(
		User actingUser,
		UUID sectionId,
		String studentUsername
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(sectionId, "sectionId");
		String sanitizedStudent = normalizeDisplayName(
			studentUsername,
			"studentUsername"
		);
		ClassSection section = getClassSection(sectionId);
		Semester semester = getSemester(section.getSemesterId());
		ensureSemesterAcceptsChanges(semester);
		boolean selfEnrollment = actingUser
			.getUsername()
			.equalsIgnoreCase(sanitizedStudent);
		if (!selfEnrollment) {
			ensureClassSectionManagement(actingUser, section);
		}
		User student = findUser(sanitizedStudent).orElseThrow(() ->
			new IllegalArgumentException("User not found: " + sanitizedStudent)
		);
		if (student.getRole() != Role.STUDENT) {
			throw new IllegalArgumentException(
				"Only student accounts may enroll in class sections"
			);
		}
		if (section.includesStudent(student.getUsername())) {
			throw new IllegalStateException(
				"Student is already part of this section"
			);
		}
		ClassSection updated = section.addStudent(student.getUsername());
		replaceClassSection(updated);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.CLASS_SECTION,
			sectionId.toString(),
			"ADD_STUDENT",
			student.getUsername(),
			null,
			"ADDED"
		);
		return updated;
	}

	public ClassSection removeStudentFromClassSection(
		User actingUser,
		UUID sectionId,
		String studentUsername
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(sectionId, "sectionId");
		String sanitizedStudent = normalizeDisplayName(
			studentUsername,
			"studentUsername"
		);
		ClassSection section = getClassSection(sectionId);
		Semester semester = getSemester(section.getSemesterId());
		ensureSemesterAcceptsChanges(semester);
		boolean selfRemoval = actingUser
			.getUsername()
			.equalsIgnoreCase(sanitizedStudent);
		if (!selfRemoval) {
			ensureClassSectionManagement(actingUser, section);
		}
		if (!section.includesStudent(sanitizedStudent)) {
			throw new IllegalArgumentException(
				"Student is not part of this class section"
			);
		}
		ClassSection updated = section.removeStudent(sanitizedStudent);
		replaceClassSection(updated);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.CLASS_SECTION,
			sectionId.toString(),
			"REMOVE_STUDENT",
			sanitizedStudent,
			"PRESENT",
			"REMOVED"
		);
		return updated;
	}

	public Schedule createSchedule(
		User actingUser,
		String roomName,
		LocalDateTime start,
		LocalDateTime end
	) {
		return createSchedule(
			actingUser,
			roomName,
			start.toLocalDate(),
			start.toLocalTime(),
			end.toLocalTime(),
			RecurrenceRule.none(),
			List.of()
		);
	}

	public Schedule createSchedule(
		User actingUser,
		String roomName,
		LocalDate firstOccurrenceDate,
		LocalTime startTime,
		LocalTime endTime,
		RecurrenceRule recurrenceRule,
		Collection<LocalDate> skippedDates
	) {
		requireScheduleCreationPermission(actingUser);
		Objects.requireNonNull(roomName, "roomName");
		Objects.requireNonNull(firstOccurrenceDate, "firstOccurrenceDate");
		Objects.requireNonNull(startTime, "startTime");
		Objects.requireNonNull(endTime, "endTime");
		Objects.requireNonNull(recurrenceRule, "recurrenceRule");
		Room room = getRoomByName(roomName);
		LocalDateTime firstStart = firstOccurrenceDate.atTime(startTime);
		LocalDateTime firstEnd = firstOccurrenceDate.atTime(endTime);
		ensureNoConflict(room, firstStart, firstEnd, null);
		Schedule schedule = createScheduleInternal(
			room,
			firstOccurrenceDate,
			startTime,
			endTime,
			actingUser.getUsername(),
			recurrenceRule,
			skippedDates
		);
		schedules.add(schedule);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.SCHEDULE,
			schedule.getId().toString(),
			"CREATE",
			"schedule",
			null,
			describeSchedule(schedule)
		);
		notificationService.notifyScheduleCreated(schedule, actingUser);
		return schedule;
	}

	public List<Schedule> createSchedules(
		User actingUser,
		String roomName,
		List<TimeSlot> slots
	) {
		requireScheduleCreationPermission(actingUser);
		Objects.requireNonNull(slots, "slots");
		if (slots.isEmpty()) {
			throw new IllegalArgumentException(
				"At least one time slot is required"
			);
		}
		Room room = getRoomByName(roomName);
		List<Schedule> newBookings = new ArrayList<>();
		for (TimeSlot slot : slots) {
			ensureNoConflict(room, slot.start(), slot.end(), null);
			LocalDateTime slotStart = slot.start();
			LocalDateTime slotEnd = slot.end();
			newBookings.add(
				createScheduleInternal(
					room,
					slotStart.toLocalDate(),
					slotStart.toLocalTime(),
					slotEnd.toLocalTime(),
					actingUser.getUsername(),
					RecurrenceRule.none(),
					List.of()
				)
			);
		}
		schedules.addAll(newBookings);
		persist();
		for (Schedule schedule : newBookings) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SCHEDULE,
				schedule.getId().toString(),
				"CREATE",
				"schedule",
				null,
				describeSchedule(schedule)
			);
			notificationService.notifyScheduleCreated(schedule, actingUser);
		}
		return List.copyOf(newBookings);
	}

	public List<Schedule> listSchedules(User actingUser) {
		if (
			actingUser.getRole().canManageAllBookings() ||
			actingUser.getRole() == Role.STUDENT
		) {
			return Collections.unmodifiableList(schedules);
		}
		return Collections.unmodifiableList(
			schedules
				.stream()
				.filter(schedule -> schedule.isOwnedBy(actingUser.getUsername())
				)
				.toList()
		);
	}

	public List<AttendanceSnapshot> listScheduleAttendees(
		User actingUser,
		UUID bookingId
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Schedule schedule = findSchedule(bookingId);
		if (!canViewAttendees(actingUser, schedule)) {
			throw new SecurityException(
				"Cannot view attendees for this schedule"
			);
		}
		Comparator<AttendanceSnapshot> comparator = Comparator.comparing(
			(AttendanceSnapshot snap) -> !snap.owner()
		)
			.thenComparingInt(snap -> attendancePriority(snap.status()))
			.thenComparing(snap -> snap.username().toLowerCase(Locale.ROOT));
		return schedule
			.getAttendees()
			.entrySet()
			.stream()
			.map(entry ->
				new AttendanceSnapshot(
					entry.getKey(),
					entry.getValue().status(),
					entry.getValue().respondedAt(),
					schedule.isOwnedBy(entry.getKey())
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
		Schedule schedule = findSchedule(bookingId);
		ensureScheduleManagement(actingUser, schedule);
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
			if (schedule.isAttendee(username)) {
				continue;
			}
			AttendanceStatus status = autoAccept
				? AttendanceStatus.ACCEPTED
				: AttendanceStatus.PENDING;
			LocalDateTime respondedAt = autoAccept ? LocalDateTime.now() : null;
			schedule.setAttendance(username, status, respondedAt);
			invited.add(username);
		}
		if (invited.isEmpty()) {
			return;
		}
		persist();
		for (String invitee : invited) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SCHEDULE,
				bookingId.toString(),
				"INVITE",
				invitee,
				null,
				autoAccept
					? AttendanceStatus.ACCEPTED.name()
					: AttendanceStatus.PENDING.name()
			);
		}
		notificationService.notifyScheduleInvitation(
			schedule,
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
		Schedule schedule = findSchedule(bookingId);
		String username = actingUser.getUsername();
		if (!schedule.isAttendee(username)) {
			throw new SecurityException("You are not invited to this schedule");
		}
		AttendanceStatus previous = schedule.getAttendanceStatus(username);
		if (previous == status) {
			return;
		}
		schedule.setAttendance(username, status, LocalDateTime.now());
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.SCHEDULE,
			bookingId.toString(),
			"RSVP",
			username,
			previous == null ? null : previous.name(),
			status.name()
		);
		notificationService.notifyScheduleRsvpUpdate(
			schedule,
			username,
			status,
			actingUser
		);
	}

	public void sendScheduleReminder(
		User actingUser,
		UUID bookingId,
		boolean includePending,
		String note
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Schedule schedule = findSchedule(bookingId);
		ensureScheduleManagement(actingUser, schedule);
		LinkedHashSet<String> recipients = new LinkedHashSet<>();
		for (Map.Entry<String, Attendance> entry : schedule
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
		notificationService.notifyScheduleReminder(
			schedule,
			actingUser,
			recipients,
			note
		);
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.SCHEDULE,
			bookingId.toString(),
			"REMINDER",
			includePending ? "ACCEPTED,PENDING" : "ACCEPTED",
			null,
			String.join(",", recipients)
		);
	}

	public List<AuditLogEntry> getAuditHistoryForSchedule(
		User actingUser,
		UUID bookingId
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Optional<Schedule> match = schedules
			.stream()
			.filter(b -> b.getId().equals(bookingId))
			.findFirst();
		if (match.isPresent()) {
			ensureScheduleAccess(actingUser, match.get());
		} else if (!actingUser.getRole().canManageAllBookings()) {
			throw new SecurityException(
				"Cannot view history for schedule " + bookingId
			);
		}
		String target = bookingId.toString();
		return auditEntries
			.stream()
			.filter(
				entry ->
					entry.getTargetType() == AuditLogEntry.TargetType.SCHEDULE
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
		List<Schedule> accessible = listSchedules(actingUser);
		List<RoomUsageSnapshot> snapshots = new ArrayList<>();
		for (Room room : rooms) {
			List<RoomUsageSnapshot.ScheduleSlice> slices = new ArrayList<>();
			for (Schedule schedule : accessible) {
				if (
					!schedule
						.getRoom()
						.getName()
						.equalsIgnoreCase(room.getName())
				) {
					continue;
				}
				LocalDateTime scheduleStart = scheduleStart(schedule);
				LocalDateTime scheduleEnd = scheduleEnd(schedule);
				if (!scheduleEnd.isAfter(rangeStart)) {
					continue;
				}
				if (!scheduleStart.isBefore(rangeEnd)) {
					continue;
				}
				LocalDateTime sliceStart = scheduleStart.isBefore(rangeStart)
					? rangeStart
					: scheduleStart;
				LocalDateTime sliceEnd = scheduleEnd.isAfter(rangeEnd)
					? rangeEnd
					: scheduleEnd;
				if (!sliceStart.isBefore(sliceEnd)) {
					continue;
				}
				boolean clippedStart = scheduleStart.isBefore(sliceStart);
				boolean clippedEnd = scheduleEnd.isAfter(sliceEnd);
				RoomUsageSnapshot.ScheduleSlice slice =
					new RoomUsageSnapshot.ScheduleSlice(
						schedule,
						sliceStart,
						sliceEnd,
						clippedStart,
						clippedEnd
					);
				slices.add(slice);
			}
			slices.sort(
				Comparator.comparing(
					RoomUsageSnapshot.ScheduleSlice::sliceStart
				)
			);
			long totalMinutes = 0L;
			long occupiedMinutes = 0L;
			LocalDateTime blockStart = null;
			LocalDateTime blockEnd = null;
			List<TimelineEvent> events = new ArrayList<>();
			for (RoomUsageSnapshot.ScheduleSlice slice : slices) {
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
		List<Schedule> accessible = new ArrayList<>(listSchedules(actingUser));
		Set<UUID> seen = accessible
			.stream()
			.map(Schedule::getId)
			.collect(Collectors.toCollection(LinkedHashSet::new));
		String username = actingUser.getUsername();
		if (
			!actingUser.getRole().canManageAllBookings() &&
			actingUser.getRole() != Role.STUDENT
		) {
			for (Schedule schedule : schedules) {
				if (
					schedule.isAttendee(username) && seen.add(schedule.getId())
				) {
					accessible.add(schedule);
				}
			}
		}
		List<Schedule> upcoming = accessible
			.stream()
			.filter(schedule -> !scheduleStart(schedule).isBefore(now))
			.filter(schedule -> scheduleStart(schedule).isBefore(horizon))
			.sorted(Comparator.comparing(SchedulerSystem::scheduleStart))
			.limit(DASHBOARD_UPCOMING_LIMIT)
			.toList();
		List<DashboardMetrics.PendingApproval> pendingApprovals =
			new ArrayList<>();
		for (Schedule schedule : accessible) {
			if (!scheduleEnd(schedule).isAfter(now)) {
				continue;
			}
			if (scheduleStart(schedule).isAfter(horizon)) {
				continue;
			}
			Schedule.Attendance attendance = schedule.getAttendance(username);
			if (
				attendance != null &&
				attendance.status() == AttendanceStatus.PENDING
			) {
				pendingApprovals.add(
					new DashboardMetrics.PendingApproval(schedule, 1, true)
				);
			}
			boolean canManageBooking =
				actingUser.getRole().canManageAllBookings() ||
				schedule.isOwnedBy(username);
			if (!canManageBooking) {
				continue;
			}
			int pendingOthers = (int) schedule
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
						schedule,
						pendingOthers,
						false
					)
				);
			}
		}
		pendingApprovals.sort(
			Comparator.comparing(pa -> scheduleStart(pa.schedule()))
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
			actingUser.getRole() != Role.STUDENT
		) {
			filteredUsage = usageSnapshots
				.stream()
				.filter(snapshot -> snapshot.scheduleCount() > 0)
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
		int schedulesToday = (int) schedules
			.stream()
			.filter(schedule ->
				scheduleStart(schedule).toLocalDate().equals(rangeStart)
			)
			.count();
		int currentCapacity = schedules
			.stream()
			.filter(schedule -> !scheduleStart(schedule).isAfter(now))
			.filter(schedule -> scheduleEnd(schedule).isAfter(now))
			.mapToInt(schedule -> schedule.getRoom().getCapacity())
			.sum();
		int maxCapacity = rooms.stream().mapToInt(Room::getCapacity).sum();
		int schedulesCreatedToday = (int) auditEntries
			.stream()
			.filter(
				entry ->
					entry.getTargetType() == AuditLogEntry.TargetType.SCHEDULE
			)
			.filter(entry -> "CREATE".equalsIgnoreCase(entry.getAction()))
			.filter(entry ->
				entry.getOccurredAt().toLocalDate().equals(rangeStart)
			)
			.count();
		int totalSections = classSections.size();
		int activeSections = totalSections;
		int draftSections = 0;
		int archivedSections = 0;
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
			Math.max(maxCapacity, 0),
			totalSections,
			activeSections,
			draftSections,
			archivedSections
		);
	}

	public void clearNotifications(User actingUser) {
		Objects.requireNonNull(actingUser, "actingUser");
		notificationService.clearInAppNotifications(actingUser.getUsername());
	}

	public int exportSchedules(User actingUser, Path targetFile)
		throws IOException {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(targetFile, "targetFile");
		List<Schedule> accessible = listSchedules(actingUser);
		List<String> headers = List.of("Room", "Start", "End", "BookedBy");
		List<List<String>> rows = accessible
			.stream()
			.map(schedule ->
				List.of(
					schedule.getRoom().getName(),
					scheduleStart(schedule).format(BULK_DATE_TIME_FORMAT),
					scheduleEnd(schedule).format(BULK_DATE_TIME_FORMAT),
					schedule.getBookedBy()
				)
			)
			.toList();
		BulkScheduleIO.write(targetFile, headers, rows);
		return accessible.size();
	}

	public BulkImportResult importSchedules(User actingUser, Path sourceFile)
		throws IOException {
		requireScheduleCreationPermission(actingUser);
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
			SCHEDULED_BY_HEADER_KEYS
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
					"No booked-by column found; new schedules will be assigned to " +
					actingUser.getUsername()
				)
			);
		}
		List<Schedule> staged = new ArrayList<>();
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
						"Cannot assign schedules to user " +
						owner +
						" without elevated permissions"
					)
				);
				continue;
			}
			if (
				ConflictChecker.findConflict(
					schedules,
					room,
					start,
					end,
					null
				).isPresent()
			) {
				errors.add(
					new BulkImportResult.Issue(
						rowNumber,
						"Conflicts with an existing schedule"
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
						"Conflicts with another imported schedule"
					)
				);
				continue;
			}
			Schedule schedule = createScheduleInternal(
				room,
				start.toLocalDate(),
				start.toLocalTime(),
				end.toLocalTime(),
				userForBooking.getUsername(),
				RecurrenceRule.none(),
				List.of()
			);
			staged.add(schedule);
		}
		if (!staged.isEmpty()) {
			schedules.addAll(staged);
			persist();
			for (Schedule schedule : staged) {
				recordAudit(
					actingUser,
					AuditLogEntry.TargetType.SCHEDULE,
					schedule.getId().toString(),
					"CREATE",
					"schedule",
					null,
					describeSchedule(schedule)
				);
				notificationService.notifyScheduleCreated(schedule, actingUser);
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

	public void cancelSchedule(User actingUser, UUID bookingId) {
		Schedule schedule = findSchedule(bookingId);
		ensureScheduleAccess(actingUser, schedule);
		String previousState = describeSchedule(schedule);
		schedules.remove(schedule);
		persist();
		recordAudit(
			actingUser,
			AuditLogEntry.TargetType.SCHEDULE,
			bookingId.toString(),
			"DELETE",
			"schedule",
			previousState,
			null
		);
		notificationService.notifyScheduleCancelled(schedule, actingUser, null);
	}

	public BulkCancellationResult cancelSchedules(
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
		List<Schedule> toCancel = new ArrayList<>();
		LinkedHashMap<UUID, BulkCancellationResult.SkippedReason> skipped =
			new LinkedHashMap<>();
		LinkedHashMap<UUID, String> previousStates = new LinkedHashMap<>();
		for (UUID id : uniqueIds) {
			Schedule schedule = schedules
				.stream()
				.filter(candidate -> candidate.getId().equals(id))
				.findFirst()
				.orElse(null);
			if (schedule == null) {
				skipped.put(id, BulkCancellationResult.SkippedReason.NOT_FOUND);
				continue;
			}
			try {
				ensureScheduleAccess(actingUser, schedule);
			} catch (SecurityException ignored) {
				skipped.put(
					id,
					BulkCancellationResult.SkippedReason.NOT_MANAGEABLE
				);
				continue;
			}
			toCancel.add(schedule);
			previousStates.put(id, describeSchedule(schedule));
		}
		if (!toCancel.isEmpty()) {
			schedules.removeAll(toCancel);
			persist();
			for (Schedule schedule : toCancel) {
				UUID id = schedule.getId();
				recordAudit(
					actingUser,
					AuditLogEntry.TargetType.SCHEDULE,
					id.toString(),
					"DELETE",
					"schedule",
					previousStates.get(id),
					null
				);
				notificationService.notifyScheduleCancelled(
					schedule,
					actingUser,
					null
				);
			}
		}
		return new BulkCancellationResult(List.copyOf(toCancel), skipped);
	}

	public Schedule updateSchedule(
		User actingUser,
		UUID bookingId,
		LocalDateTime start,
		LocalDateTime end
	) {
		Schedule schedule = findSchedule(bookingId);
		return updateSchedule(
			actingUser,
			bookingId,
			start.toLocalDate(),
			start.toLocalTime(),
			end.toLocalTime(),
			schedule.getRecurrenceRule(),
			schedule.getSkippedDates()
		);
	}

	public Schedule updateSchedule(
		User actingUser,
		UUID bookingId,
		LocalDate firstOccurrenceDate,
		LocalTime startTime,
		LocalTime endTime,
		RecurrenceRule recurrenceRule,
		Collection<LocalDate> skippedDates
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(bookingId, "bookingId");
		Objects.requireNonNull(firstOccurrenceDate, "firstOccurrenceDate");
		Objects.requireNonNull(startTime, "startTime");
		Objects.requireNonNull(endTime, "endTime");
		Objects.requireNonNull(recurrenceRule, "recurrenceRule");
		Schedule schedule = findSchedule(bookingId);
		ensureScheduleAccess(actingUser, schedule);
		LocalDateTime newStart = firstOccurrenceDate.atTime(startTime);
		LocalDateTime newEnd = firstOccurrenceDate.atTime(endTime);
		ensureNoConflict(
			schedule.getRoom(),
			newStart,
			newEnd,
			schedule.getId()
		);
		RecurrenceRule sanitizedRule = recurrenceRule;
		Collection<LocalDate> sanitizedSkipped = skippedDates == null
			? List.of()
			: skippedDates;
		LocalDateTime previousStart = scheduleStart(schedule);
		LocalDateTime previousEnd = scheduleEnd(schedule);
		RecurrenceRule previousRule = schedule.getRecurrenceRule();
		Set<LocalDate> previousSkipped = new LinkedHashSet<>(
			schedule.getSkippedDates()
		);
		schedule.applyTemplate(
			firstOccurrenceDate,
			startTime,
			endTime,
			sanitizedRule
		);
		schedule.replaceSkippedDates(sanitizedSkipped);
		persist();
		LocalDateTime currentStart = scheduleStart(schedule);
		LocalDateTime currentEnd = scheduleEnd(schedule);
		boolean startChanged = !previousStart.equals(currentStart);
		boolean endChanged = !previousEnd.equals(currentEnd);
		if (startChanged) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SCHEDULE,
				bookingId.toString(),
				"UPDATE",
				"start",
				previousStart.toString(),
				currentStart.toString()
			);
		}
		if (endChanged) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SCHEDULE,
				bookingId.toString(),
				"UPDATE",
				"end",
				previousEnd.toString(),
				currentEnd.toString()
			);
		}
		if (!previousRule.toString().equals(sanitizedRule.toString())) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SCHEDULE,
				bookingId.toString(),
				"UPDATE",
				"recurrence",
				previousRule.toString(),
				sanitizedRule.toString()
			);
		}
		Set<LocalDate> currentSkipped = new LinkedHashSet<>(
			schedule.getSkippedDates()
		);
		if (!previousSkipped.equals(currentSkipped)) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SCHEDULE,
				bookingId.toString(),
				"UPDATE",
				"skippedDates",
				formatSkippedDates(previousSkipped),
				formatSkippedDates(currentSkipped)
			);
		}
		if (startChanged || endChanged) {
			notificationService.notifyScheduleUpdated(
				schedule,
				actingUser,
				previousStart,
				previousEnd
			);
		}
		return schedule;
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

	public List<Schedule> findConflicts(
		String roomName,
		List<TimeSlot> slots,
		UUID excludeId
	) {
		Objects.requireNonNull(slots, "slots");
		Room room = getRoomByName(roomName);
		Set<Schedule> conflicts = new LinkedHashSet<>();
		for (TimeSlot slot : slots) {
			conflicts.addAll(
				ConflictChecker.findConflicts(
					schedules,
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
				schedules,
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

	public boolean canOverwriteSchedules(
		User actingUser,
		List<Schedule> conflicts
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(conflicts, "conflicts");
		if (conflicts.isEmpty()) {
			return false;
		}
		return conflicts
			.stream()
			.allMatch(conflict -> canAccessSchedule(actingUser, conflict));
	}

	public void overwriteSchedules(User actingUser, List<Schedule> conflicts) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(conflicts, "conflicts");
		if (conflicts.isEmpty()) {
			return;
		}
		for (Schedule conflict : conflicts) {
			ensureScheduleAccess(actingUser, conflict);
		}
		Set<UUID> conflictIds = conflicts
			.stream()
			.map(Schedule::getId)
			.collect(Collectors.toSet());
		boolean removed = schedules.removeIf(schedule ->
			conflictIds.contains(schedule.getId())
		);
		if (removed) {
			persist();
			for (Schedule conflict : conflicts) {
				recordAudit(
					actingUser,
					AuditLogEntry.TargetType.SCHEDULE,
					conflict.getId().toString(),
					"DELETE",
					"schedule",
					describeSchedule(conflict),
					null
				);
				notificationService.notifyScheduleCancelled(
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

	private List<String> sanitizeStudentList(List<String> studentUsernames) {
		if (studentUsernames == null || studentUsernames.isEmpty()) {
			return List.of();
		}
		LinkedHashMap<String, String> normalized = new LinkedHashMap<>();
		for (String candidate : studentUsernames) {
			if (candidate == null || candidate.isBlank()) {
				continue;
			}
			String sanitized = normalizeDisplayName(
				candidate,
				"studentUsername"
			);
			User user = findUser(sanitized).orElseThrow(() ->
				new IllegalArgumentException("User not found: " + sanitized)
			);
			if (user.getRole() != Role.STUDENT) {
				throw new IllegalArgumentException(
					"Only students can be rostered in class sections"
				);
			}
			String key = user.getUsername().toLowerCase(Locale.ROOT);
			normalized.putIfAbsent(key, user.getUsername());
		}
		return List.copyOf(normalized.values());
	}

	private void ensureClassSectionManagement(
		User actingUser,
		ClassSection section
	) {
		Objects.requireNonNull(actingUser, "actingUser");
		Objects.requireNonNull(section, "section");
		if (actingUser.getRole().canManageRooms()) {
			return;
		}
		if (
			actingUser
				.getUsername()
				.equalsIgnoreCase(section.getAdviserUsername())
		) {
			return;
		}
		throw new SecurityException("Cannot manage this class section");
	}

	private void ensureSemesterCodeUnique(String code, UUID excludeId) {
		boolean exists = semesters
			.stream()
			.anyMatch(
				semester ->
					semester.getCode().equalsIgnoreCase(code) &&
					(excludeId == null || !semester.getId().equals(excludeId))
			);
		if (exists) {
			throw new IllegalArgumentException(
				"Semester code already exists: " + code
			);
		}
	}

	private void ensureSemesterAcceptsChanges(Semester semester) {
		if (semester.getStatus() == Semester.Status.CLOSED) {
			throw new IllegalStateException(
				"Cannot modify class sections for a closed semester"
			);
		}
	}

	private Semester getSemester(UUID semesterId) {
		return semesters
			.stream()
			.filter(semester -> semester.getId().equals(semesterId))
			.findFirst()
			.orElseThrow(() ->
				new IllegalArgumentException(
					"Semester not found: " + semesterId
				)
			);
	}

	private void replaceSemester(Semester updated) {
		for (int i = 0; i < semesters.size(); i++) {
			if (semesters.get(i).getId().equals(updated.getId())) {
				semesters.set(i, updated);
				return;
			}
		}
		throw new IllegalStateException(
			"Semester not tracked in memory: " + updated.getId()
		);
	}

	private ClassSection getClassSection(UUID sectionId) {
		return classSections
			.stream()
			.filter(section -> section.getId().equals(sectionId))
			.findFirst()
			.orElseThrow(() ->
				new IllegalArgumentException(
					"Class section not found: " + sectionId
				)
			);
	}

	private void replaceClassSection(ClassSection updated) {
		for (int i = 0; i < classSections.size(); i++) {
			if (classSections.get(i).getId().equals(updated.getId())) {
				classSections.set(i, updated);
				return;
			}
		}
		throw new IllegalStateException(
			"Class section not tracked in memory: " + updated.getId()
		);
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

	private Schedule findSchedule(UUID id) {
		return schedules
			.stream()
			.filter(b -> b.getId().equals(id))
			.findFirst()
			.orElseThrow(() ->
				new IllegalArgumentException("Schedule not found: " + id)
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
		fileManager.persistAll(
			users,
			rooms,
			schedules,
			semesters,
			classSections
		);
	}

	private void ensureNoConflict(
		Room room,
		LocalDateTime start,
		LocalDateTime end,
		UUID excludeId
	) {
		ConflictChecker.findConflict(
			schedules,
			room,
			start,
			end,
			excludeId
		).ifPresent(conflict -> {
			throw new IllegalStateException(
				"Requested slot conflicts with schedule " + conflict.getId()
			);
		});
	}

	private Schedule createScheduleInternal(
		Room room,
		LocalDate firstOccurrenceDate,
		LocalTime startTime,
		LocalTime endTime,
		String username,
		RecurrenceRule recurrenceRule,
		Collection<LocalDate> skippedDates
	) {
		Schedule schedule = new Schedule(
			room,
			firstOccurrenceDate,
			startTime,
			endTime,
			username,
			recurrenceRule
		);
		if (skippedDates != null && !skippedDates.isEmpty()) {
			schedule.replaceSkippedDates(skippedDates);
		}
		return schedule;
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
		List<Schedule> roomBookings = getRoomBookings(room, excludeId);
		LocalDateTime candidateStart = desiredStart;
		for (Schedule schedule : roomBookings) {
			LocalDateTime scheduleEnd = scheduleEnd(schedule);
			if (!scheduleEnd.isAfter(candidateStart)) {
				continue;
			}
			LocalDateTime candidateEnd = candidateStart.plus(duration);
			LocalDateTime scheduleStart = scheduleStart(schedule);
			if (!candidateEnd.isAfter(scheduleStart)) {
				return Optional.of(new TimeSlot(candidateStart, candidateEnd));
			}
			candidateStart = scheduleEnd;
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
		List<Schedule> roomBookings = getRoomBookings(room, excludeId);
		LocalDateTime candidateEnd = desiredStart;
		for (int index = roomBookings.size() - 1; index >= 0; index--) {
			Schedule schedule = roomBookings.get(index);
			LocalDateTime scheduleStart = scheduleStart(schedule);
			if (!scheduleStart.isBefore(candidateEnd)) {
				continue;
			}
			LocalDateTime candidateStart = candidateEnd.minus(duration);
			LocalDateTime scheduleEnd = scheduleEnd(schedule);
			if (!candidateStart.isBefore(scheduleEnd)) {
				return Optional.of(new TimeSlot(candidateStart, candidateEnd));
			}
			candidateEnd = scheduleStart;
		}
		return Optional.of(
			new TimeSlot(candidateEnd.minus(duration), candidateEnd)
		);
	}

	private List<Schedule> getRoomBookings(Room room, UUID excludeId) {
		return schedules
			.stream()
			.filter(schedule ->
				schedule.getRoom().getName().equalsIgnoreCase(room.getName())
			)
			.filter(
				schedule ->
					excludeId == null || !schedule.getId().equals(excludeId)
			)
			.sorted(Comparator.comparing(SchedulerSystem::scheduleStart))
			.toList();
	}

	private boolean canViewAttendees(User actingUser, Schedule schedule) {
		return (
			actingUser.getRole().canManageAllBookings() ||
			schedule.isOwnedBy(actingUser.getUsername()) ||
			schedule.isAttendee(actingUser.getUsername())
		);
	}

	private void ensureScheduleManagement(User actingUser, Schedule schedule) {
		if (
			actingUser.getRole().canManageAllBookings() ||
			schedule.isOwnedBy(actingUser.getUsername())
		) {
			return;
		}
		throw new SecurityException(
			"Cannot modify attendees for this schedule"
		);
	}

	private int attendancePriority(AttendanceStatus status) {
		return switch (status) {
			case ACCEPTED -> 0;
			case PENDING -> 1;
			case DECLINED -> 2;
		};
	}

	private void recordSemesterChanges(
		User actingUser,
		Semester previous,
		Semester updated
	) {
		if (!previous.getCode().equals(updated.getCode())) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SEMESTER,
				updated.getId().toString(),
				"UPDATE",
				"code",
				previous.getCode(),
				updated.getCode()
			);
		}
		if (!previous.getName().equals(updated.getName())) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SEMESTER,
				updated.getId().toString(),
				"UPDATE",
				"name",
				previous.getName(),
				updated.getName()
			);
		}
		if (!previous.getStartDate().equals(updated.getStartDate())) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SEMESTER,
				updated.getId().toString(),
				"UPDATE",
				"startDate",
				previous.getStartDate().toString(),
				updated.getStartDate().toString()
			);
		}
		if (!previous.getEndDate().equals(updated.getEndDate())) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SEMESTER,
				updated.getId().toString(),
				"UPDATE",
				"endDate",
				previous.getEndDate().toString(),
				updated.getEndDate().toString()
			);
		}
		if (previous.getStatus() != updated.getStatus()) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.SEMESTER,
				updated.getId().toString(),
				"UPDATE",
				"status",
				previous.getStatus().name(),
				updated.getStatus().name()
			);
		}
	}

	private void recordClassSectionUpdates(
		User actingUser,
		ClassSection previous,
		ClassSection updated
	) {
		String targetId = updated.getId().toString();
		if (!previous.getName().equals(updated.getName())) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.CLASS_SECTION,
				targetId,
				"UPDATE",
				"name",
				previous.getName(),
				updated.getName()
			);
		}
		if (
			!previous
				.getAdviserUsername()
				.equalsIgnoreCase(updated.getAdviserUsername())
		) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.CLASS_SECTION,
				targetId,
				"UPDATE",
				"adviser",
				previous.getAdviserUsername(),
				updated.getAdviserUsername()
			);
		}
		if (!previous.getStudents().equals(updated.getStudents())) {
			recordAudit(
				actingUser,
				AuditLogEntry.TargetType.CLASS_SECTION,
				targetId,
				"UPDATE",
				"students",
				Integer.toString(previous.studentCount()),
				Integer.toString(updated.studentCount())
			);
		}
	}

	private String normalizeCode(String value, String fieldName) {
		String sanitized = Objects.requireNonNull(value, fieldName).trim();
		if (sanitized.isEmpty()) {
			throw new IllegalArgumentException(fieldName + " is required");
		}
		return sanitized.toUpperCase(Locale.ROOT);
	}

	private String normalizeDisplayName(String value, String fieldName) {
		String sanitized = Objects.requireNonNull(value, fieldName).trim();
		if (sanitized.isEmpty()) {
			throw new IllegalArgumentException(fieldName + " is required");
		}
		return sanitized;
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

	private String describeSchedule(Schedule schedule) {
		return (
			schedule.getRoom().getName() +
			" | " +
			scheduleStart(schedule) +
			" -> " +
			scheduleEnd(schedule) +
			" | " +
			schedule.getBookedBy()
		);
	}

	private static LocalDateTime scheduleStart(Schedule schedule) {
		return schedule
			.getFirstOccurrenceDate()
			.atTime(schedule.getStartTime());
	}

	private static LocalDateTime scheduleEnd(Schedule schedule) {
		return schedule.getFirstOccurrenceDate().atTime(schedule.getEndTime());
	}

	private static String formatSkippedDates(Set<LocalDate> dates) {
		if (dates == null || dates.isEmpty()) {
			return "";
		}
		return dates
			.stream()
			.sorted()
			.map(LocalDate::toString)
			.collect(Collectors.joining(","));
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

	private void requireScheduleCreationPermission(User actingUser) {
		if (actingUser == null) {
			throw new SecurityException("User must be logged in");
		}
		Role role = actingUser.getRole();
		if (!role.canManageAllBookings()) {
			throw new SecurityException(
				"Only staff members can create schedules"
			);
		}
	}

	private void ensureScheduleAccess(User actingUser, Schedule schedule) {
		if (actingUser.getRole().canManageAllBookings()) {
			return;
		}
		if (!schedule.isOwnedBy(actingUser.getUsername())) {
			throw new SecurityException(
				"Cannot modify schedules for other users"
			);
		}
	}

	private boolean canAccessSchedule(User actingUser, Schedule schedule) {
		try {
			ensureScheduleAccess(actingUser, schedule);
			return true;
		} catch (SecurityException ex) {
			return false;
		}
	}

	private User instantiateUser(Role role, String username, String password) {
		return switch (role) {
			case ADMIN -> new Admin(username, password);
			case TEACHER -> new Teacher(username, password);
			case STUDENT -> new Student(username, password);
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
