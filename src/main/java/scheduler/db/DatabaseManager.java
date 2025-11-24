package scheduler.db;

import java.sql.Connection;
import java.sql.DriverManager;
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
			// Create Classrooms table
			String sqlClassrooms =
				"CREATE TABLE IF NOT EXISTS classrooms (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"name TEXT NOT NULL UNIQUE," +
				"capacity INTEGER NOT NULL" +
				");";
			stmt.execute(sqlClassrooms);

			// Create Sections table
			String sqlSections =
				"CREATE TABLE IF NOT EXISTS sections (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"name TEXT NOT NULL UNIQUE," +
				"size INTEGER NOT NULL," +
				"duration_minutes INTEGER DEFAULT 60" +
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

			// Seed data if empty
			ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM classrooms");
			if (rs.next() && rs.getInt(1) == 0) {
				stmt.execute(
					"INSERT INTO classrooms (name, capacity) VALUES ('Room 101', 30)"
				);
				stmt.execute(
					"INSERT INTO classrooms (name, capacity) VALUES ('Room 102', 25)"
				);
				stmt.execute(
					"INSERT INTO classrooms (name, capacity) VALUES ('Lab A', 20)"
				);
				System.out.println("Seeded classrooms.");
			}

			rs = stmt.executeQuery("SELECT COUNT(*) FROM sections");
			if (rs.next() && rs.getInt(1) == 0) {
				stmt.execute(
					"INSERT INTO sections (name, size, duration_minutes) VALUES ('Math 101', 25, 60)"
				);
				stmt.execute(
					"INSERT INTO sections (name, size, duration_minutes) VALUES ('Physics 101', 20, 90)"
				);
				stmt.execute(
					"INSERT INTO sections (name, size, duration_minutes) VALUES ('History 101', 30, 45)"
				);
				System.out.println("Seeded sections.");
			}

			System.out.println("Database initialized.");
		} catch (SQLException e) {
			System.err.println(
				"Error initializing database: " + e.getMessage()
			);
		}
	}
}
