package scheduler.db;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import scheduler.config.DefaultDataProvider;
import scheduler.config.DefaultDataProvider.ClassroomSeed;
import scheduler.config.DefaultDataProvider.ScheduleSeed;
import scheduler.config.DefaultDataProvider.SectionDefaults;
import scheduler.config.DefaultDataProvider.SectionSeed;
import scheduler.config.DefaultDataProvider.SeedData;

public class DatabaseManager {

	private static final String DB_URL = "jdbc:sqlite:scheduler.db";
	private static final Path DB_PATH = Paths.get("scheduler.db");
	private static final SectionDefaults SECTION_DEFAULTS =
		DefaultDataProvider.getSectionDefaults();
	private static final SeedData SEED_DATA = DefaultDataProvider.getSeedData();

	public static Connection connect() throws SQLException {
		return DriverManager.getConnection(DB_URL);
	}

	public static void initialize() {
		boolean dbExists = Files.exists(DB_PATH);
		try (
			Connection conn = connect();
			Statement stmt = conn.createStatement()
		) {
			createTables(stmt);

			if (!dbExists) {
				seedData(conn);
				System.out.println("Database initialized (fresh).");
			} else {
				System.out.println(
					"Database already exists; skipping seeding."
				);
			}
		} catch (SQLException e) {
			System.err.println(
				"Error initializing database: " + e.getMessage()
			);
		}
	}

	private static void createTables(Statement stmt) throws SQLException {
		// Create Instructors table
		String sqlInstructors =
			"CREATE TABLE IF NOT EXISTS instructors (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL UNIQUE" +
			");";
		stmt.execute(sqlInstructors);

		// Create Users table
		String sqlUsers =
			"CREATE TABLE IF NOT EXISTS users (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL," +
			"role TEXT," +
			"department TEXT," +
			"email TEXT" +
			");";
		stmt.execute(sqlUsers);

		// Create Classrooms table
		String sqlClassrooms =
			"CREATE TABLE IF NOT EXISTS classrooms (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL UNIQUE," +
			"capacity INTEGER NOT NULL," +
			"room_type TEXT DEFAULT 'LECTURE'," +
			"building TEXT," +
			"status TEXT," +
			"utilization TEXT" +
			");";
		stmt.execute(sqlClassrooms);

		// Create Sections table (defaults sourced from default.json)
		String defaultColor = SECTION_DEFAULTS.getColor() != null
			? SECTION_DEFAULTS.getColor().replace("'", "''")
			: "#3498db";
		int defaultDuration = SECTION_DEFAULTS.getDurationMinutes();
		String sqlSections = String.format(
			"CREATE TABLE IF NOT EXISTS sections (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL UNIQUE," +
			"size INTEGER NOT NULL," +
			"duration_minutes INTEGER DEFAULT %d," +
			"color TEXT DEFAULT '%s'," +
			"instructor_id INTEGER," +
			"required_room_type TEXT," +
			"FOREIGN KEY (instructor_id) REFERENCES instructors(id)" +
			");",
			defaultDuration,
			defaultColor
		);
		stmt.execute(sqlSections);

		// Create Schedules table
		String sqlSchedules =
			"CREATE TABLE IF NOT EXISTS schedules (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"section_id INTEGER NOT NULL," +
			"classroom_id INTEGER NOT NULL," +
			"day_of_week INTEGER NOT NULL," +
			"start_time INTEGER NOT NULL," +
			"end_time INTEGER NOT NULL," +
			"FOREIGN KEY (section_id) REFERENCES sections(id)," +
			"FOREIGN KEY (classroom_id) REFERENCES classrooms(id)" +
			");";
		stmt.execute(sqlSchedules);
	}

	private static void seedData(Connection conn) throws SQLException {
		insertInstructors(conn, SEED_DATA.getInstructors());
		insertClassrooms(conn, SEED_DATA.getClassrooms());
		for (SectionSeed sectionSeed : SEED_DATA.getSections()) {
			insertSectionSeed(conn, sectionSeed);
		}
		System.out.println("Seeded sections and schedules.");
	}

	private static void insertInstructors(
		Connection conn,
		List<String> instructors
	) throws SQLException {
		if (instructors == null || instructors.isEmpty()) {
			return;
		}
		String sql = "INSERT INTO instructors (name) VALUES (?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			for (String name : instructors) {
				pstmt.setString(1, name);
				pstmt.executeUpdate();
			}
		}
		System.out.println("Seeded instructors.");
	}

	private static void insertClassrooms(
		Connection conn,
		List<ClassroomSeed> classrooms
	) throws SQLException {
		if (classrooms == null || classrooms.isEmpty()) {
			return;
		}
		String sql =
			"INSERT INTO classrooms (name, capacity, room_type) VALUES (?, ?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			for (ClassroomSeed room : classrooms) {
				pstmt.setString(1, room.getName());
				pstmt.setInt(2, room.getCapacity());
				pstmt.setString(3, room.getRoomType());
				pstmt.executeUpdate();
			}
		}
		System.out.println("Seeded classrooms.");
	}

	private static void insertSectionSeed(
		Connection conn,
		SectionSeed sectionSeed
	) throws SQLException {
		if (sectionSeed == null) {
			return;
		}
		int instructorId = findInstructorId(conn, sectionSeed.getInstructor());
		int sectionDuration = calculateSectionDuration(
			sectionSeed.getSchedules()
		);

		String sqlSection =
			"INSERT INTO sections (name, size, duration_minutes, color, instructor_id) VALUES (?, ?, ?, ?, ?)";

		int sectionId = -1;
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				sqlSection,
				Statement.RETURN_GENERATED_KEYS
			)
		) {
			pstmt.setString(1, sectionSeed.getName());
			pstmt.setInt(2, sectionSeed.getSize());
			pstmt.setInt(3, sectionDuration);
			pstmt.setString(4, sectionSeed.getColor());
			if (instructorId != -1) {
				pstmt.setInt(5, instructorId);
			} else {
				pstmt.setNull(5, java.sql.Types.INTEGER);
			}
			pstmt.executeUpdate();

			try (ResultSet rs = pstmt.getGeneratedKeys()) {
				if (rs.next()) {
					sectionId = rs.getInt(1);
				}
			}
		}

		if (sectionId == -1) {
			return;
		}

		insertSchedules(conn, sectionId, sectionSeed.getSchedules());
	}

	private static void insertSchedules(
		Connection conn,
		int sectionId,
		List<ScheduleSeed> schedules
	) throws SQLException {
		if (schedules == null || schedules.isEmpty()) {
			return;
		}
		for (ScheduleSeed schedule : schedules) {
			if (schedule == null) {
				continue;
			}
			int[] times = parseTimeRange(schedule.getTime());
			int start = times[0];
			int end = times[1];
			int roomId = findClassroomId(conn, schedule.getRoom());
			if (roomId == -1) {
				continue;
			}
			insertScheduleForDays(
				conn,
				sectionId,
				roomId,
				schedule.getDays(),
				start,
				end
			);
		}
	}

	private static void insertScheduleForDays(
		Connection conn,
		int sectionId,
		int roomId,
		String days,
		int start,
		int end
	) throws SQLException {
		if (days == null || days.isEmpty()) {
			return;
		}
		if (days.contains("M")) {
			insertSchedule(conn, sectionId, roomId, 1, start, end);
		}
		if (days.contains("Th")) {
			insertSchedule(conn, sectionId, roomId, 4, start, end);
		}
		String tempDays = days.replace("Th", "");
		if (tempDays.contains("T")) {
			insertSchedule(conn, sectionId, roomId, 2, start, end);
		}
		if (days.contains("W")) {
			insertSchedule(conn, sectionId, roomId, 3, start, end);
		}
		if (days.contains("F")) {
			insertSchedule(conn, sectionId, roomId, 5, start, end);
		}
	}

	private static int findInstructorId(Connection conn, String instructorName)
		throws SQLException {
		if (instructorName == null || instructorName.isBlank()) {
			return -1;
		}
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				"SELECT id FROM instructors WHERE name = ?"
			)
		) {
			pstmt.setString(1, instructorName);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return rs.getInt(1);
				}
			}
		}
		return -1;
	}

	private static int findClassroomId(Connection conn, String roomName)
		throws SQLException {
		if (roomName == null || roomName.isBlank()) {
			return -1;
		}
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				"SELECT id FROM classrooms WHERE name = ?"
			)
		) {
			pstmt.setString(1, roomName);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return rs.getInt(1);
				}
			}
		}
		return -1;
	}

	private static void insertSchedule(
		Connection conn,
		int sectionId,
		int roomId,
		int day,
		int start,
		int end
	) throws SQLException {
		String sql =
			"INSERT INTO schedules (section_id, classroom_id, day_of_week, start_time, end_time) VALUES (?, ?, ?, ?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setInt(1, sectionId);
			pstmt.setInt(2, roomId);
			pstmt.setInt(3, day);
			pstmt.setInt(4, start);
			pstmt.setInt(5, end);
			pstmt.executeUpdate();
		}
	}

	private static int[] parseTimeRange(String timeRange) {
		// "9:00AM - 10:30AM"
		String[] parts = timeRange.split(" - ");
		return new int[] { parseTime(parts[0]), parseTime(parts[1]) };
	}

	private static int calculateSectionDuration(List<ScheduleSeed> schedules) {
		int defaultDuration = SECTION_DEFAULTS.getDurationMinutes();
		if (schedules == null || schedules.isEmpty()) {
			return defaultDuration;
		}

		int maxDuration = 0;
		for (ScheduleSeed schedule : schedules) {
			if (schedule == null || schedule.getTime() == null) {
				continue;
			}
			int[] times = parseTimeRange(schedule.getTime());
			int duration = times[1] - times[0];
			if (duration > maxDuration) {
				maxDuration = duration;
			}
		}

		return maxDuration > 0 ? maxDuration : defaultDuration;
	}

	private static int parseTime(String timeStr) {
		// "9:00AM" -> minutes
		timeStr = timeStr.trim();
		boolean isPM = timeStr.toUpperCase().endsWith("PM");
		boolean isAM = timeStr.toUpperCase().endsWith("AM");

		String time = timeStr.replace("AM", "").replace("PM", "").trim();
		String[] hm = time.split(":");
		int h = Integer.parseInt(hm[0]);
		int m = Integer.parseInt(hm[1]);

		if (isPM && h != 12) h += 12;
		if (isAM && h == 12) h = 0;

		return h * 60 + m;
	}
}
