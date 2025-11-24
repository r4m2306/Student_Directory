package scheduler.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {

	private static final String DB_URL = "jdbc:sqlite:scheduler.db";

	public static Connection connect() throws SQLException {
		return DriverManager.getConnection(DB_URL);
	}

	public static void initialize() {
		try (
			Connection conn = connect();
			Statement stmt = conn.createStatement()
		) {
			// Drop existing tables for a clean slate (Development Mode)
			stmt.execute("DROP TABLE IF EXISTS schedules");
			stmt.execute("DROP TABLE IF EXISTS sections");
			stmt.execute("DROP TABLE IF EXISTS classrooms");
			stmt.execute("DROP TABLE IF EXISTS instructors");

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

			// Create Sections table
			String sqlSections =
				"CREATE TABLE IF NOT EXISTS sections (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"name TEXT NOT NULL UNIQUE," +
				"size INTEGER NOT NULL," +
				"duration_minutes INTEGER DEFAULT 60," +
				"color TEXT DEFAULT '#3498db'," + // Added color
				"instructor_id INTEGER," + // Added instructor_id
				"required_room_type TEXT," + // Added required_room_type
				"FOREIGN KEY (instructor_id) REFERENCES instructors(id)" +
				");";
			stmt.execute(sqlSections);

			// Create Schedules table
			// Storing time as minutes from midnight (e.g., 0 = 00:00, 420 = 07:00)
			String sqlSchedules =
				"CREATE TABLE IF NOT EXISTS schedules (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"section_id INTEGER NOT NULL," +
				"classroom_id INTEGER NOT NULL," +
				"day_of_week INTEGER NOT NULL," + // 1=Monday, 7=Sunday
				"start_time INTEGER NOT NULL," +
				"end_time INTEGER NOT NULL," +
				"FOREIGN KEY (section_id) REFERENCES sections(id)," +
				"FOREIGN KEY (classroom_id) REFERENCES classrooms(id)" +
				");";
			stmt.execute(sqlSchedules);

			// Seed data
			seedData(conn);

			System.out.println("Database initialized.");
		} catch (SQLException e) {
			System.err.println(
				"Error initializing database: " + e.getMessage()
			);
		}
	}

	private static void seedData(Connection conn) throws SQLException {
		try (Statement stmt = conn.createStatement()) {
			// 0. Seed Instructors
			String[] instructors = {
				"Espinosa, Kathryn Faith B.",
				"Solomon, Francis",
				"Jade Macailing",
				"Pacpakin, Jessa C.",
				"Bantigue, Dominic Ramos",
				"Dayrit, Reinamie",
			};
			for (String name : instructors) {
				stmt.execute(
					"INSERT INTO instructors (name) VALUES ('" + name + "')"
				);
			}
			System.out.println("Seeded instructors.");

			// 1. Seed Classrooms
			String[][] rooms = {
				{ "403", "40", "LECTURE" },
				{ "COMLAB1", "40", "LAB" },
				{ "402", "40", "LECTURE" },
				{ "PHYLAB", "40", "LAB" },
				{ "COMLAB2", "40", "LAB" },
				{ "DINING", "40", "LECTURE" },
			};

			for (String[] room : rooms) {
				String sql = String.format(
					"INSERT INTO classrooms (name, capacity, room_type) VALUES ('%s', %s, '%s')",
					room[0],
					room[1],
					room[2]
				);
				stmt.execute(sql);
			}
			System.out.println("Seeded classrooms.");
		}

		// 2. Seed Sections and Schedules

		// 1. Platform Technology (Operating Systems)
		insertSectionWithSchedule(
			conn,
			"Platform Tech (Operating Systems)",
			40,
			"#e74c3c",
			"Espinosa, Kathryn Faith B.",
			new String[] { "M", "3:00PM - 5:00PM", "403" },
			new String[] { "F", "1:00PM - 4:00PM", "COMLAB1" }
		);

		// 2. Object-Oriented Programming
		insertSectionWithSchedule(
			conn,
			"Object-Oriented Programming",
			40,
			"#3498db",
			"Solomon, Francis",
			new String[] { "M", "5:00PM - 7:00PM", "COMLAB1" },
			new String[] { "W", "7:30AM - 10:30AM", "COMLAB1" }
		);

		// 3. Readings in Philippine History
		insertSectionWithSchedule(
			conn,
			"Readings in Phil. History",
			40,
			"#f1c40f",
			"Pacpakin, Jessa C.",
			new String[] { "MTh", "10:30AM - 12:00PM", "402" }
		);

		// 4. Data Structures and Algorithms
		insertSectionWithSchedule(
			conn,
			"Data Structures and Algorithms",
			40,
			"#2ecc71",
			"Solomon, Francis",
			new String[] { "T", "8:00AM - 10:00AM", "PHYLAB" },
			new String[] { "M", "7:30AM - 10:30AM", "COMLAB2" }
		);

		// 5. Human-Computer Interaction
		insertSectionWithSchedule(
			conn,
			"Human-Computer Interaction",
			40,
			"#9b59b6",
			"Bantigue, Dominic Ramos",
			new String[] { "T", "1:00PM - 3:00PM", "DINING" },
			new String[] { "W", "3:00PM - 6:00PM", "COMLAB1" }
		);

		// 6. Principles of Communication
		insertSectionWithSchedule(
			conn,
			"Principles of Communication",
			40,
			"#e67e22",
			"Dayrit, Reinamie",
			new String[] { "Th", "7:30AM - 10:30AM", "402" }
		);

		System.out.println("Seeded sections and schedules.");
	}

	private static void insertSectionWithSchedule(
		Connection conn,
		String name,
		int size,
		String color,
		String instructorName,
		String[]... schedules
	) throws SQLException {
		// Lookup Instructor
		int instructorId = -1;
		if (instructorName != null) {
			try (
				PreparedStatement pstmt = conn.prepareStatement(
					"SELECT id FROM instructors WHERE name = ?"
				)
			) {
				pstmt.setString(1, instructorName);
				try (ResultSet rs = pstmt.executeQuery()) {
					if (rs.next()) instructorId = rs.getInt(1);
				}
			}
		}

		// Insert Section
		String sqlSection =
			"INSERT INTO sections (name, size, color, instructor_id) VALUES (?, ?, ?, ?)";

		int sectionId = -1;
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				sqlSection,
				Statement.RETURN_GENERATED_KEYS
			)
		) {
			pstmt.setString(1, name);
			pstmt.setInt(2, size);
			pstmt.setString(3, color);
			if (instructorId != -1) {
				pstmt.setInt(4, instructorId);
			} else {
				pstmt.setNull(4, java.sql.Types.INTEGER);
			}
			pstmt.executeUpdate();

			try (ResultSet rs = pstmt.getGeneratedKeys()) {
				if (rs.next()) {
					sectionId = rs.getInt(1);
				}
			}
		}

		if (sectionId == -1) return;

		// Insert Schedules
		for (String[] sched : schedules) {
			String days = sched[0]; // e.g., "MW", "MTh", "T"
			String timeRange = sched[1]; // e.g., "9:00AM - 10:30AM"
			String roomName = sched[2];

			// Parse Time
			int[] times = parseTimeRange(timeRange);
			int start = times[0];
			int end = times[1];

			// Get Room ID
			int roomId = -1;
			try (
				PreparedStatement pstmtRoom = conn.prepareStatement(
					"SELECT id FROM classrooms WHERE name = ?"
				)
			) {
				pstmtRoom.setString(1, roomName);
				try (ResultSet rsRoom = pstmtRoom.executeQuery()) {
					if (rsRoom.next()) {
						roomId = rsRoom.getInt(1);
					}
				}
			}

			// Parse Days and Insert
			// Simple parser for M, T, W, Th, F, S, Su
			// Note: "Th" must be checked before "T"
			// "MTh" -> M and Th

			if (days.contains("M")) insertSchedule(
				conn,
				sectionId,
				roomId,
				1,
				start,
				end
			);
			if (days.contains("Th")) insertSchedule(
				conn,
				sectionId,
				roomId,
				4,
				start,
				end
			);

			String tempDays = days.replace("Th", ""); // Remove Th
			if (tempDays.contains("T")) insertSchedule(
				conn,
				sectionId,
				roomId,
				2,
				start,
				end
			);

			if (days.contains("W")) insertSchedule(
				conn,
				sectionId,
				roomId,
				3,
				start,
				end
			);
			if (days.contains("F")) insertSchedule(
				conn,
				sectionId,
				roomId,
				5,
				start,
				end
			);
		}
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
