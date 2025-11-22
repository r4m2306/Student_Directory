package scheduler.service;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import scheduler.Role;
import scheduler.model.AuditLogEntry;
import scheduler.model.ClassSection;
import scheduler.model.RecurrenceRule;
import scheduler.model.RecurrenceRule.Frequency;
import scheduler.model.RecurrenceRule.WeekOfMonth;
import scheduler.model.RecurrenceRule.WeekdayInMonth;
import scheduler.model.Room;
import scheduler.model.Schedule;
import scheduler.model.Schedule.Attendance;
import scheduler.model.Schedule.AttendanceStatus;
import scheduler.model.Semester;
import scheduler.user.Admin;
import scheduler.user.Student;
import scheduler.user.Teacher;
import scheduler.user.User;

/**
 * Persists users, rooms, and bookings using an embedded SQLite database.
 */
public final class Database {

	private static final String DATABASE_NAME = "scheduler.db";

	private final Path dataDirectory;
	private final Path databaseFile;
	private final String jdbcUrl;

	public Database() {
		this(Paths.get("data"));
	}

	public Database(Path dataDirectory) {
		this.dataDirectory = dataDirectory;
		ensureDirectory();
		this.databaseFile = dataDirectory.resolve(DATABASE_NAME);
		this.jdbcUrl = "jdbc:sqlite:" + databaseFile.toAbsolutePath();
		initializeSchema();
	}

	public List<User> loadUsers() {
		List<User> results = new ArrayList<>();
		String sql =
			"SELECT username, password, role FROM users ORDER BY username";
		try (
			Connection conn = getConnection();
			PreparedStatement ps = conn.prepareStatement(sql)
		) {
			enableForeignKeys(conn);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					String username = rs.getString("username");
					String password = rs.getString("password");
					Role role = Role.fromString(rs.getString("role"));
					results.add(instantiateUser(role, username, password));
				}
			}
		} catch (SQLException e) {
			throw new IllegalStateException(
				"Unable to load users from database",
				e
			);
		}
		return results;
	}

	public List<Room> loadRooms() {
		List<Room> results = new ArrayList<>();
		String sql =
			"SELECT name, capacity, description FROM rooms ORDER BY name";
		try (
			Connection conn = getConnection();
			PreparedStatement ps = conn.prepareStatement(sql)
		) {
			enableForeignKeys(conn);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					String name = rs.getString("name");
					int capacity = rs.getInt("capacity");
					String description = rs.getString("description");
					results.add(new Room(name, capacity, description));
				}
			}
		} catch (SQLException e) {
			throw new IllegalStateException(
				"Unable to load rooms from database",
				e
			);
		}
		return results;
	}

	public List<Semester> loadSemesters() {
		List<Semester> results = new ArrayList<>();
		String sql =
			"SELECT id, code, name, start_date, end_date, status FROM semesters ORDER BY start_date";
		try (
			Connection conn = getConnection();
			PreparedStatement ps = conn.prepareStatement(sql)
		) {
			enableForeignKeys(conn);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					UUID id = UUID.fromString(rs.getString("id"));
					String code = rs.getString("code");
					String name = rs.getString("name");
					LocalDate start = LocalDate.parse(
						rs.getString("start_date")
					);
					LocalDate end = LocalDate.parse(rs.getString("end_date"));
					Semester.Status status = Semester.Status.valueOf(
						rs.getString("status")
					);
					results.add(
						Semester.restore(id, code, name, start, end, status)
					);
				}
			}
		} catch (SQLException e) {
			throw new IllegalStateException(
				"Unable to load semesters from database",
				e
			);
		}
		return results;
	}

	public List<ClassSection> loadClassSections(List<Semester> semesters) {
		Map<UUID, Semester> semesterIndex = semesters
			.stream()
			.collect(Collectors.toMap(Semester::getId, semester -> semester));
		List<ClassSection> sections = new ArrayList<>();
		String enrollmentSql =
			"SELECT section_id, student_username FROM class_section_students";
		String sectionSql =
			"SELECT id, semester_id, name, adviser_username FROM class_sections ORDER BY name";
		try (Connection conn = getConnection()) {
			enableForeignKeys(conn);
			Map<UUID, List<String>> enrollmentIndex = new HashMap<>();
			try (
				PreparedStatement enrollmentPs = conn.prepareStatement(
					enrollmentSql
				);
				ResultSet enrollmentRs = enrollmentPs.executeQuery()
			) {
				while (enrollmentRs.next()) {
					UUID sectionId = UUID.fromString(
						enrollmentRs.getString("section_id")
					);
					String username = enrollmentRs.getString(
						"student_username"
					);
					enrollmentIndex
						.computeIfAbsent(sectionId, ignored -> new ArrayList<>()
						)
						.add(username);
				}
			}
			try (
				PreparedStatement sectionPs = conn.prepareStatement(sectionSql);
				ResultSet rs = sectionPs.executeQuery()
			) {
				while (rs.next()) {
					UUID id = UUID.fromString(rs.getString("id"));
					UUID semesterId = UUID.fromString(
						rs.getString("semester_id")
					);
					if (!semesterIndex.containsKey(semesterId)) {
						continue;
					}
					String name = rs.getString("name");
					String adviser = rs.getString("adviser_username");
					List<String> students = enrollmentIndex.getOrDefault(
						id,
						List.of()
					);
					sections.add(
						ClassSection.restore(
							id,
							semesterId,
							name,
							adviser,
							students
						)
					);
				}
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Unable to load class sections", e);
		}
		return sections;
	}

	public List<Schedule> loadSchedules() {
		String sql =
			"SELECT s.id, s.room_name, s.first_occurrence_date, s.start_time, s.end_time, " +
			"s.recurrence_frequency, s.recurrence_interval, s.recurrence_days_of_week, " +
			"s.recurrence_days_of_month, s.recurrence_weekdays_in_month, s.recurrence_until, " +
			"s.recurrence_count, s.scheduled_by, s.status, s.suspended_at, s.cancelled_at, " +
			"r.capacity, r.description " +
			"FROM schedules s " +
			"JOIN rooms r ON r.name = s.room_name " +
			"ORDER BY s.first_occurrence_date, s.start_time";
		Map<String, Room> roomCache = new HashMap<>();
		List<Schedule> results = new ArrayList<>();
		Map<UUID, Schedule> scheduleIndex = new HashMap<>();
		try (
			Connection conn = getConnection();
			PreparedStatement ps = conn.prepareStatement(sql)
		) {
			enableForeignKeys(conn);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					String roomName = rs.getString("room_name");
					int capacity = rs.getInt("capacity");
					String description = rs.getString("description");
					String cacheKey = roomName.toLowerCase(Locale.ROOT);
					Room room = roomCache.get(cacheKey);
					if (room == null) {
						room = new Room(roomName, capacity, description);
						roomCache.put(cacheKey, room);
					}
					UUID scheduleId = UUID.fromString(rs.getString("id"));
					LocalDate firstDate = LocalDate.parse(
						rs.getString("first_occurrence_date")
					);
					LocalTime startTime = LocalTime.parse(
						rs.getString("start_time")
					);
					LocalTime endTime = LocalTime.parse(
						rs.getString("end_time")
					);
					RecurrenceRule recurrenceRule = hydrateRecurrence(rs);
					String scheduledBy = rs.getString("scheduled_by");
					Schedule.Status status = Schedule.Status.valueOf(
						rs.getString("status")
					);
					LocalDateTime suspendedAt = parseDateTime(
						rs.getString("suspended_at")
					);
					LocalDateTime cancelledAt = parseDateTime(
						rs.getString("cancelled_at")
					);
					Schedule schedule = new Schedule(
						scheduleId,
						room,
						firstDate,
						startTime,
						endTime,
						scheduledBy,
						recurrenceRule,
						status,
						suspendedAt,
						cancelledAt,
						Map.of(),
						Set.of()
					);
					results.add(schedule);
					scheduleIndex.put(scheduleId, schedule);
				}
			}
			loadScheduleAttendees(conn, scheduleIndex);
			loadScheduleSkippedDates(conn, scheduleIndex);
		} catch (SQLException e) {
			throw new IllegalStateException(
				"Unable to load schedules from database",
				e
			);
		}
		return results;
	}

	private void loadScheduleAttendees(
		Connection conn,
		Map<UUID, Schedule> schedules
	) throws SQLException {
		String sql =
			"SELECT schedule_id, username, status, responded_at FROM schedule_attendees";
		Map<UUID, Map<String, Attendance>> attendanceBySchedule =
			new HashMap<>();
		try (
			PreparedStatement ps = conn.prepareStatement(sql);
			ResultSet rs = ps.executeQuery()
		) {
			while (rs.next()) {
				UUID scheduleId = UUID.fromString(rs.getString("schedule_id"));
				Map<String, Attendance> bucket =
					attendanceBySchedule.computeIfAbsent(scheduleId, ignored ->
						new LinkedHashMap<>()
					);
				AttendanceStatus status = AttendanceStatus.valueOf(
					rs.getString("status")
				);
				String respondedText = rs.getString("responded_at");
				LocalDateTime respondedAt = respondedText == null
					? null
					: LocalDateTime.parse(respondedText);
				bucket.put(
					rs.getString("username"),
					new Attendance(status, respondedAt)
				);
			}
		}
		for (Map.Entry<UUID, Schedule> entry : schedules.entrySet()) {
			Schedule schedule = entry.getValue();
			Map<String, Attendance> attendance = attendanceBySchedule.get(
				entry.getKey()
			);
			schedule.replaceAttendees(
				attendance == null ? Map.of() : attendance
			);
		}
	}

	private void loadScheduleSkippedDates(
		Connection conn,
		Map<UUID, Schedule> schedules
	) throws SQLException {
		String sql =
			"SELECT schedule_id, skipped_date FROM schedule_skipped_dates";
		Map<UUID, List<LocalDate>> skippedBySchedule = new HashMap<>();
		try (
			PreparedStatement ps = conn.prepareStatement(sql);
			ResultSet rs = ps.executeQuery()
		) {
			while (rs.next()) {
				UUID scheduleId = UUID.fromString(rs.getString("schedule_id"));
				LocalDate skippedDate = LocalDate.parse(
					rs.getString("skipped_date")
				);
				skippedBySchedule
					.computeIfAbsent(scheduleId, ignored -> new ArrayList<>())
					.add(skippedDate);
			}
		}
		for (Map.Entry<UUID, Schedule> entry : schedules.entrySet()) {
			List<LocalDate> skipped = skippedBySchedule.get(entry.getKey());
			if (skipped != null) {
				entry.getValue().replaceSkippedDates(skipped);
			}
		}
	}

	private RecurrenceRule hydrateRecurrence(ResultSet rs) throws SQLException {
		String frequencyText = rs.getString("recurrence_frequency");
		Frequency frequency = frequencyText == null
			? Frequency.NONE
			: Frequency.valueOf(frequencyText);
		RecurrenceRule.Builder builder = RecurrenceRule.builder(frequency);
		int interval = rs.getInt("recurrence_interval");
		if (interval < 1) {
			interval = 1;
		}
		builder.interval(interval);
		builder.daysOfWeek(
			parseDaysOfWeek(rs.getString("recurrence_days_of_week"))
		);
		builder.daysOfMonth(
			parseDaysOfMonth(rs.getString("recurrence_days_of_month"))
		);
		builder.weekdaysInMonth(
			parseWeekdaysInMonth(rs.getString("recurrence_weekdays_in_month"))
		);
		String untilText = rs.getString("recurrence_until");
		if (untilText != null && !untilText.isBlank()) {
			builder.until(LocalDate.parse(untilText));
		}
		int count = rs.getInt("recurrence_count");
		if (!rs.wasNull()) {
			builder.occurrenceCount(count);
		}
		return builder.build();
	}

	private static LocalDateTime parseDateTime(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return LocalDateTime.parse(value);
	}

	private static List<DayOfWeek> parseDaysOfWeek(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		String[] tokens = text.split(",");
		List<DayOfWeek> results = new ArrayList<>(tokens.length);
		for (String token : tokens) {
			String trimmed = token.trim();
			if (!trimmed.isEmpty()) {
				results.add(DayOfWeek.valueOf(trimmed));
			}
		}
		return List.copyOf(results);
	}

	private static List<Integer> parseDaysOfMonth(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		String[] tokens = text.split(",");
		List<Integer> results = new ArrayList<>(tokens.length);
		for (String token : tokens) {
			String trimmed = token.trim();
			if (!trimmed.isEmpty()) {
				results.add(Integer.parseInt(trimmed));
			}
		}
		return List.copyOf(results);
	}

	private static List<WeekdayInMonth> parseWeekdaysInMonth(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		String[] tokens = text.split(",");
		List<WeekdayInMonth> results = new ArrayList<>(tokens.length);
		for (String token : tokens) {
			String trimmed = token.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			String[] parts = trimmed.split(":");
			if (parts.length != 2) {
				continue;
			}
			WeekOfMonth week = WeekOfMonth.valueOf(parts[0].trim());
			DayOfWeek day = DayOfWeek.valueOf(parts[1].trim());
			results.add(new WeekdayInMonth(week, day));
		}
		return List.copyOf(results);
	}

	private static String serializeDaysOfWeek(List<DayOfWeek> days) {
		if (days == null || days.isEmpty()) {
			return null;
		}
		return days
			.stream()
			.map(DayOfWeek::name)
			.collect(Collectors.joining(","));
	}

	private static String serializeDaysOfMonth(List<Integer> days) {
		if (days == null || days.isEmpty()) {
			return null;
		}
		return days
			.stream()
			.map(String::valueOf)
			.collect(Collectors.joining(","));
	}

	private static String serializeWeekdaysInMonth(
		List<WeekdayInMonth> patterns
	) {
		if (patterns == null || patterns.isEmpty()) {
			return null;
		}
		return patterns
			.stream()
			.map(
				pattern ->
					pattern.weekOfMonth().name() +
					":" +
					pattern.dayOfWeek().name()
			)
			.collect(Collectors.joining(","));
	}

	private static void setNullableString(
		PreparedStatement ps,
		int index,
		String value
	) throws SQLException {
		if (value == null || value.isBlank()) {
			ps.setNull(index, Types.VARCHAR);
		} else {
			ps.setString(index, value);
		}
	}

	private static void setNullableInteger(
		PreparedStatement ps,
		int index,
		Integer value
	) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.INTEGER);
		} else {
			ps.setInt(index, value);
		}
	}

	public List<AuditLogEntry> loadAuditLog() {
		List<AuditLogEntry> results = new ArrayList<>();
		String sql =
			"SELECT id, target_type, target_id, action, field_name, old_value, new_value, actor, occurred_at " +
			"FROM audit_log ORDER BY occurred_at DESC, id DESC";
		try (
			Connection conn = getConnection();
			PreparedStatement ps = conn.prepareStatement(sql)
		) {
			enableForeignKeys(conn);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					AuditLogEntry.TargetType targetType =
						AuditLogEntry.TargetType.valueOf(
							rs.getString("target_type")
						);
					String occurredAt = rs.getString("occurred_at");
					results.add(
						AuditLogEntry.newEntry(
							targetType,
							rs.getString("target_id"),
							rs.getString("action"),
							rs.getString("field_name"),
							rs.getString("old_value"),
							rs.getString("new_value"),
							rs.getString("actor"),
							LocalDateTime.parse(occurredAt)
						).withId(rs.getLong("id"))
					);
				}
			}
		} catch (SQLException e) {
			throw new IllegalStateException(
				"Unable to load audit log entries from database",
				e
			);
		}
		return results;
	}

	public AuditLogEntry appendAuditEntry(AuditLogEntry entry) {
		Objects.requireNonNull(entry, "entry");
		String sql =
			"INSERT INTO audit_log (target_type, target_id, action, field_name, old_value, new_value, actor, occurred_at) " +
			"VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
		try (
			Connection conn = getConnection();
			PreparedStatement ps = conn.prepareStatement(sql);
			Statement idLookup = conn.createStatement()
		) {
			enableForeignKeys(conn);
			ps.setString(1, entry.getTargetType().name());
			ps.setString(2, entry.getTargetId());
			ps.setString(3, entry.getAction());
			ps.setString(4, entry.getFieldName());
			ps.setString(5, entry.getOldValue());
			ps.setString(6, entry.getNewValue());
			ps.setString(7, entry.getActor());
			ps.setString(8, entry.getOccurredAt().toString());
			ps.executeUpdate();
			try (
				ResultSet rs = idLookup.executeQuery(
					"SELECT last_insert_rowid()"
				)
			) {
				if (rs.next()) {
					long id = rs.getLong(1);
					return entry.withId(id);
				}
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Unable to append audit entry", e);
		}
		return entry;
	}

	public void persistAll(
		List<User> users,
		List<Room> rooms,
		List<Schedule> schedules,
		List<Semester> semesters,
		List<ClassSection> classSections
	) {
		Objects.requireNonNull(users, "users");
		Objects.requireNonNull(rooms, "rooms");
		Objects.requireNonNull(schedules, "schedules");
		Objects.requireNonNull(semesters, "semesters");
		Objects.requireNonNull(classSections, "classSections");
		try (Connection conn = getConnection()) {
			enableForeignKeys(conn);
			conn.setAutoCommit(false);
			try {
				clearTable(conn, "class_section_students");
				clearTable(conn, "class_sections");
				clearTable(conn, "semesters");
				clearTable(conn, "schedule_skipped_dates");
				clearTable(conn, "schedule_attendees");
				clearTable(conn, "schedules");
				clearTable(conn, "rooms");
				clearTable(conn, "users");
				insertUsers(conn, users);
				insertRooms(conn, rooms);
				insertSemesters(conn, semesters);
				insertSchedules(conn, schedules);
				insertScheduleAttendees(conn, schedules);
				insertScheduleSkippedDates(conn, schedules);
				insertClassSections(conn, classSections);
				insertClassSectionStudents(conn, classSections);
				conn.commit();
			} catch (SQLException e) {
				rollbackQuietly(conn);
				throw e;
			}
		} catch (SQLException e) {
			throw new IllegalStateException(
				"Unable to persist scheduler data",
				e
			);
		}
	}

	private Connection getConnection() throws SQLException {
		try {
			return DriverManager.getConnection(jdbcUrl);
		} catch (SQLException ex) {
			if (
				ex.getMessage() != null &&
				ex.getMessage().contains("No suitable driver")
			) {
				throw new IllegalStateException(
					"SQLite JDBC driver not found. Add sqlite-jdbc to the classpath.",
					ex
				);
			}
			throw ex;
		}
	}

	private void initializeSchema() {
		try (
			Connection conn = getConnection();
			Statement stmt = conn.createStatement()
		) {
			enableForeignKeys(conn);
			stmt.executeUpdate("DROP TABLE IF EXISTS booking_attendees");
			stmt.executeUpdate("DROP TABLE IF EXISTS bookings");
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS users (" +
				"username TEXT PRIMARY KEY," +
				"password TEXT NOT NULL," +
				"role TEXT NOT NULL" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS rooms (" +
				"name TEXT PRIMARY KEY," +
				"capacity INTEGER NOT NULL," +
				"description TEXT NOT NULL" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS semesters (" +
				"id TEXT PRIMARY KEY," +
				"code TEXT NOT NULL UNIQUE," +
				"name TEXT NOT NULL," +
				"start_date TEXT NOT NULL," +
				"end_date TEXT NOT NULL," +
				"status TEXT NOT NULL" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS schedules (" +
				"id TEXT PRIMARY KEY," +
				"room_name TEXT NOT NULL," +
				"first_occurrence_date TEXT NOT NULL," +
				"start_time TEXT NOT NULL," +
				"end_time TEXT NOT NULL," +
				"recurrence_frequency TEXT NOT NULL," +
				"recurrence_interval INTEGER NOT NULL," +
				"recurrence_days_of_week TEXT," +
				"recurrence_days_of_month TEXT," +
				"recurrence_weekdays_in_month TEXT," +
				"recurrence_until TEXT," +
				"recurrence_count INTEGER," +
				"scheduled_by TEXT NOT NULL," +
				"status TEXT NOT NULL," +
				"suspended_at TEXT," +
				"cancelled_at TEXT," +
				"FOREIGN KEY(room_name) REFERENCES rooms(name) ON DELETE CASCADE," +
				"FOREIGN KEY(scheduled_by) REFERENCES users(username) ON DELETE CASCADE" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS audit_log (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"target_type TEXT NOT NULL," +
				"target_id TEXT NOT NULL," +
				"action TEXT NOT NULL," +
				"field_name TEXT," +
				"old_value TEXT," +
				"new_value TEXT," +
				"actor TEXT NOT NULL," +
				"occurred_at TEXT NOT NULL" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS schedule_attendees (" +
				"schedule_id TEXT NOT NULL," +
				"username TEXT NOT NULL," +
				"status TEXT NOT NULL," +
				"responded_at TEXT," +
				"PRIMARY KEY (schedule_id, username)," +
				"FOREIGN KEY(schedule_id) REFERENCES schedules(id) ON DELETE CASCADE," +
				"FOREIGN KEY(username) REFERENCES users(username) ON DELETE CASCADE" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS schedule_skipped_dates (" +
				"schedule_id TEXT NOT NULL," +
				"skipped_date TEXT NOT NULL," +
				"PRIMARY KEY (schedule_id, skipped_date)," +
				"FOREIGN KEY(schedule_id) REFERENCES schedules(id) ON DELETE CASCADE" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS class_sections (" +
				"id TEXT PRIMARY KEY," +
				"semester_id TEXT NOT NULL," +
				"name TEXT NOT NULL," +
				"adviser_username TEXT NOT NULL," +
				"FOREIGN KEY(semester_id) REFERENCES semesters(id) ON DELETE CASCADE," +
				"FOREIGN KEY(adviser_username) REFERENCES users(username) ON DELETE CASCADE" +
				")"
			);
			stmt.executeUpdate(
				"CREATE TABLE IF NOT EXISTS class_section_students (" +
				"section_id TEXT NOT NULL," +
				"student_username TEXT NOT NULL," +
				"PRIMARY KEY (section_id, student_username)," +
				"FOREIGN KEY(section_id) REFERENCES class_sections(id) ON DELETE CASCADE," +
				"FOREIGN KEY(student_username) REFERENCES users(username) ON DELETE CASCADE" +
				")"
			);
			ensureSimpleClassSectionSchema(conn);
		} catch (SQLException e) {
			throw new IllegalStateException(
				"Unable to initialize database schema",
				e
			);
		}
	}

	private void ensureSimpleClassSectionSchema(Connection conn)
		throws SQLException {
		boolean requiresMigration = false;
		boolean hasNameColumn = false;
		try (
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(
				"PRAGMA table_info(class_sections)"
			)
		) {
			while (rs.next()) {
				String columnName = rs.getString("name");
				if ("name".equalsIgnoreCase(columnName)) {
					hasNameColumn = true;
				}
				if (
					"code".equalsIgnoreCase(columnName) ||
					"title".equalsIgnoreCase(columnName) ||
					"room_name".equalsIgnoreCase(columnName)
				) {
					requiresMigration = true;
				}
			}
		}
		if (!requiresMigration && hasNameColumn) {
			return;
		}
		boolean originalAutoCommit = conn.getAutoCommit();
		conn.setAutoCommit(false);
		disableForeignKeys(conn);
		try (Statement stmt = conn.createStatement()) {
			stmt.executeUpdate(
				"ALTER TABLE class_sections RENAME TO class_sections_legacy"
			);
			stmt.executeUpdate(
				"CREATE TABLE class_sections (" +
				"id TEXT PRIMARY KEY," +
				"semester_id TEXT NOT NULL," +
				"name TEXT NOT NULL," +
				"adviser_username TEXT NOT NULL," +
				"FOREIGN KEY(semester_id) REFERENCES semesters(id) ON DELETE CASCADE," +
				"FOREIGN KEY(adviser_username) REFERENCES users(username) ON DELETE CASCADE" +
				")"
			);
			stmt.executeUpdate(
				"INSERT INTO class_sections (" +
				"id, semester_id, name, adviser_username" +
				") SELECT " +
				"id, semester_id, COALESCE(NULLIF(title, ''), code), teacher_username " +
				"FROM class_sections_legacy"
			);
			stmt.executeUpdate("DROP TABLE class_sections_legacy");
			stmt.executeUpdate(
				"ALTER TABLE class_section_students RENAME TO class_section_students_legacy"
			);
			stmt.executeUpdate(
				"CREATE TABLE class_section_students (" +
				"section_id TEXT NOT NULL," +
				"student_username TEXT NOT NULL," +
				"PRIMARY KEY (section_id, student_username)," +
				"FOREIGN KEY(section_id) REFERENCES class_sections(id) ON DELETE CASCADE," +
				"FOREIGN KEY(student_username) REFERENCES users(username) ON DELETE CASCADE" +
				")"
			);
			stmt.executeUpdate(
				"INSERT INTO class_section_students (section_id, student_username) " +
				"SELECT section_id, student_username " +
				"FROM class_section_students_legacy " +
				"WHERE status IS NULL OR UPPER(status) != 'DROPPED'"
			);
			stmt.executeUpdate("DROP TABLE class_section_students_legacy");
			conn.commit();
		} catch (SQLException ex) {
			conn.rollback();
			throw ex;
		} finally {
			conn.setAutoCommit(originalAutoCommit);
			enableForeignKeys(conn);
		}
	}

	private void disableForeignKeys(Connection conn) throws SQLException {
		try (Statement pragma = conn.createStatement()) {
			pragma.execute("PRAGMA foreign_keys = OFF");
		}
	}

	private void ensureDirectory() {
		try {
			Files.createDirectories(dataDirectory);
		} catch (IOException e) {
			throw new IllegalStateException(
				"Unable to create data directory " + dataDirectory,
				e
			);
		}
	}

	private void enableForeignKeys(Connection conn) throws SQLException {
		try (Statement pragma = conn.createStatement()) {
			pragma.execute("PRAGMA foreign_keys = ON");
		}
	}

	private void clearTable(Connection conn, String table) throws SQLException {
		try (Statement stmt = conn.createStatement()) {
			stmt.executeUpdate("DELETE FROM " + table);
		}
	}

	private void rollbackQuietly(Connection conn) {
		if (conn == null) {
			return;
		}
		try {
			conn.rollback();
		} catch (SQLException ignored) {
			// ignore rollback failures
		}
	}

	private void insertUsers(Connection conn, List<User> users)
		throws SQLException {
		String sql =
			"INSERT INTO users (username, password, role) VALUES (?, ?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (User user : users) {
				ps.setString(1, user.getUsername());
				ps.setString(2, extractPassword(user));
				ps.setString(3, user.getRole().name());
				ps.addBatch();
			}
			ps.executeBatch();
		}
	}

	private void insertRooms(Connection conn, List<Room> rooms)
		throws SQLException {
		String sql =
			"INSERT INTO rooms (name, capacity, description) VALUES (?, ?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (Room room : rooms) {
				ps.setString(1, room.getName());
				ps.setInt(2, room.getCapacity());
				ps.setString(3, room.getDescription());
				ps.addBatch();
			}
			ps.executeBatch();
		}
	}

	private void insertSemesters(Connection conn, List<Semester> semesters)
		throws SQLException {
		String sql =
			"INSERT INTO semesters (id, code, name, start_date, end_date, status) VALUES (?, ?, ?, ?, ?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (Semester semester : semesters) {
				ps.setString(1, semester.getId().toString());
				ps.setString(2, semester.getCode());
				ps.setString(3, semester.getName());
				ps.setString(4, semester.getStartDate().toString());
				ps.setString(5, semester.getEndDate().toString());
				ps.setString(6, semester.getStatus().name());
				ps.addBatch();
			}
			ps.executeBatch();
		}
	}

	private void insertSchedules(Connection conn, List<Schedule> schedules)
		throws SQLException {
		String sql =
			"INSERT INTO schedules (" +
			"id, room_name, first_occurrence_date, start_time, end_time, " +
			"recurrence_frequency, recurrence_interval, recurrence_days_of_week, " +
			"recurrence_days_of_month, recurrence_weekdays_in_month, recurrence_until, " +
			"recurrence_count, scheduled_by, status, suspended_at, cancelled_at" +
			") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (Schedule schedule : schedules) {
				RecurrenceRule rule = schedule.getRecurrenceRule();
				ps.setString(1, schedule.getId().toString());
				ps.setString(2, schedule.getRoom().getName());
				ps.setString(3, schedule.getFirstOccurrenceDate().toString());
				ps.setString(4, schedule.getStartTime().toString());
				ps.setString(5, schedule.getEndTime().toString());
				ps.setString(6, rule.frequency().name());
				ps.setInt(7, Math.max(1, rule.interval()));
				setNullableString(
					ps,
					8,
					serializeDaysOfWeek(rule.daysOfWeek())
				);
				setNullableString(
					ps,
					9,
					serializeDaysOfMonth(rule.daysOfMonth())
				);
				setNullableString(
					ps,
					10,
					serializeWeekdaysInMonth(rule.weekdaysInMonth())
				);
				setNullableString(
					ps,
					11,
					rule.until().map(LocalDate::toString).orElse(null)
				);
				setNullableInteger(ps, 12, rule.occurrenceCount().orElse(null));
				ps.setString(13, schedule.getScheduledBy());
				ps.setString(14, schedule.getStatus().name());
				setNullableString(
					ps,
					15,
					schedule.getSuspendedAt() == null
						? null
						: schedule.getSuspendedAt().toString()
				);
				setNullableString(
					ps,
					16,
					schedule.getCancelledAt() == null
						? null
						: schedule.getCancelledAt().toString()
				);
				ps.addBatch();
			}
			ps.executeBatch();
		}
	}

	private void insertClassSections(
		Connection conn,
		List<ClassSection> classSections
	) throws SQLException {
		String sql =
			"INSERT INTO class_sections (" +
			"id, semester_id, name, adviser_username" +
			") VALUES (?, ?, ?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (ClassSection section : classSections) {
				ps.setString(1, section.getId().toString());
				ps.setString(2, section.getSemesterId().toString());
				ps.setString(3, section.getName());
				ps.setString(4, section.getAdviserUsername());
				ps.addBatch();
			}
			ps.executeBatch();
		}
	}

	private void insertScheduleAttendees(
		Connection conn,
		List<Schedule> schedules
	) throws SQLException {
		String sql =
			"INSERT INTO schedule_attendees (schedule_id, username, status, responded_at) VALUES (?, ?, ?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (Schedule schedule : schedules) {
				for (Map.Entry<String, Attendance> entry : schedule
					.getAttendees()
					.entrySet()) {
					ps.setString(1, schedule.getId().toString());
					ps.setString(2, entry.getKey());
					ps.setString(3, entry.getValue().status().name());
					LocalDateTime respondedAt = entry.getValue().respondedAt();
					if (respondedAt == null) {
						ps.setNull(4, Types.VARCHAR);
					} else {
						ps.setString(4, respondedAt.toString());
					}
					ps.addBatch();
				}
			}
			ps.executeBatch();
		}
	}

	private void insertScheduleSkippedDates(
		Connection conn,
		List<Schedule> schedules
	) throws SQLException {
		String sql =
			"INSERT INTO schedule_skipped_dates (schedule_id, skipped_date) VALUES (?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (Schedule schedule : schedules) {
				for (LocalDate skipped : schedule.getSkippedDates()) {
					ps.setString(1, schedule.getId().toString());
					ps.setString(2, skipped.toString());
					ps.addBatch();
				}
			}
			ps.executeBatch();
		}
	}

	private void insertClassSectionStudents(
		Connection conn,
		List<ClassSection> classSections
	) throws SQLException {
		String sql =
			"INSERT INTO class_section_students (section_id, student_username) VALUES (?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (ClassSection section : classSections) {
				for (String student : section.getStudents()) {
					ps.setString(1, section.getId().toString());
					ps.setString(2, student);
					ps.addBatch();
				}
			}
			ps.executeBatch();
		}
	}

	private User instantiateUser(Role role, String username, String password) {
		return switch (role) {
			case ADMIN -> new Admin(username, password);
			case TEACHER -> new Teacher(username, password);
			case STUDENT -> new Student(username, password);
		};
	}

	private String extractPassword(User user) {
		try {
			Field field = User.class.getDeclaredField("password");
			field.setAccessible(true);
			return (String) field.get(user);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(
				"Unable to access user password for persistence",
				e
			);
		}
	}
}
