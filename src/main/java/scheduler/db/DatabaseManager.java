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
import scheduler.config.DefaultDataProvider.CourseDefaults;
import scheduler.config.DefaultDataProvider.CourseSeed;
import scheduler.config.DefaultDataProvider.ScheduleSeed;
import scheduler.config.DefaultDataProvider.SectionSeed;
import scheduler.config.DefaultDataProvider.SeedData;
import scheduler.service.AuthService;
import scheduler.service.Permissions;

public class DatabaseManager {

	private static final String DB_URL = "jdbc:sqlite:scheduler.db";
	private static final Path DB_PATH = Paths.get("scheduler.db");
	private static final CourseDefaults COURSE_DEFAULTS =
		DefaultDataProvider.getCourseDefaults();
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
		// Create Roles table
		String sqlRoles =
			"CREATE TABLE IF NOT EXISTS roles (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL UNIQUE," +
			"description TEXT" +
			");";
		stmt.execute(sqlRoles);

		// Create Permissions table
		String sqlPermissions =
			"CREATE TABLE IF NOT EXISTS permissions (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"code TEXT NOT NULL UNIQUE," +
			"name TEXT NOT NULL," +
			"description TEXT," +
			"category TEXT" +
			");";
		stmt.execute(sqlPermissions);

		// Create Role-Permission junction table
		String sqlRolePermissions =
			"CREATE TABLE IF NOT EXISTS role_permissions (" +
			"role_id INTEGER NOT NULL," +
			"permission_id INTEGER NOT NULL," +
			"PRIMARY KEY (role_id, permission_id)," +
			"FOREIGN KEY (role_id) REFERENCES roles(id)," +
			"FOREIGN KEY (permission_id) REFERENCES permissions(id)" +
			");";
		stmt.execute(sqlRolePermissions);

		// Create Users table
		String sqlUsers =
			"CREATE TABLE IF NOT EXISTS users (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"username TEXT NOT NULL UNIQUE," +
			"password_hash TEXT NOT NULL," +
			"display_name TEXT," +
			"active INTEGER DEFAULT 1," +
			"role_id INTEGER," +
			"FOREIGN KEY (role_id) REFERENCES roles(id)" +
			");";
		stmt.execute(sqlUsers);

		// Create User-Permission junction table (for direct permissions)
		String sqlUserPermissions =
			"CREATE TABLE IF NOT EXISTS user_permissions (" +
			"user_id INTEGER NOT NULL," +
			"permission_id INTEGER NOT NULL," +
			"PRIMARY KEY (user_id, permission_id)," +
			"FOREIGN KEY (user_id) REFERENCES users(id)," +
			"FOREIGN KEY (permission_id) REFERENCES permissions(id)" +
			");";
		stmt.execute(sqlUserPermissions);

		// Create Sections table (Student Groups)
		String sqlSections =
			"CREATE TABLE IF NOT EXISTS sections (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL UNIQUE," +
			"year_level INTEGER," +
			"semester INTEGER," +
			"color TEXT" +
			");";
		stmt.execute(sqlSections);

		// Create Students table
		String sqlStudents =
			"CREATE TABLE IF NOT EXISTS students (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"student_id TEXT," +
			"name TEXT NOT NULL," +
			"year_level INTEGER," +
			"section_id INTEGER," +
			"FOREIGN KEY (section_id) REFERENCES sections(id)" +
			");";
		stmt.execute(sqlStudents);

		// Create Classrooms table
		String sqlClassrooms =
			"CREATE TABLE IF NOT EXISTS classrooms (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL UNIQUE," +
			"capacity INTEGER NOT NULL," +
			"room_type TEXT DEFAULT 'LECTURE'," +
			"building TEXT," +
			"status TEXT," +
			"utilization TEXT," +
			"color TEXT" +
			");";
		stmt.execute(sqlClassrooms);

		// Create Courses table
		String defaultColor = COURSE_DEFAULTS.getColor() != null
			? COURSE_DEFAULTS.getColor().replace("'", "''")
			: "#3498db";
		String sqlCourses = String.format(
			"CREATE TABLE IF NOT EXISTS courses (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"name TEXT NOT NULL UNIQUE," +
			"size INTEGER NOT NULL," +
			"color TEXT DEFAULT '%s'," +
			"instructor_id INTEGER," +
			"required_room_type TEXT," +
			"FOREIGN KEY (instructor_id) REFERENCES users(id)" +
			");",
			defaultColor
		);
		stmt.execute(sqlCourses);

		// Create Schedules table
		String sqlSchedules =
			"CREATE TABLE IF NOT EXISTS schedules (" +
			"id INTEGER PRIMARY KEY AUTOINCREMENT," +
			"course_id INTEGER NOT NULL," +
			"section_id INTEGER," + // Nullable for now, or default to 0
			"classroom_id INTEGER NOT NULL," +
			"day_of_week INTEGER NOT NULL," +
			"start_time INTEGER NOT NULL," +
			"end_time INTEGER NOT NULL," +
			"FOREIGN KEY (course_id) REFERENCES courses(id)," +
			"FOREIGN KEY (section_id) REFERENCES sections(id)," +
			"FOREIGN KEY (classroom_id) REFERENCES classrooms(id)" +
			");";
		stmt.execute(sqlSchedules);
	}

	private static void seedData(Connection conn) throws SQLException {
		// Seed permissions first
		seedPermissions(conn);

		// Seed default admin role
		int adminRoleId = seedAdminRole(conn);

		// Seed default admin user
		seedAdminUser(conn, adminRoleId);

		// Seed Teacher role
		int teacherRoleId = seedTeacherRole(conn);

		insertInstructors(conn, SEED_DATA.getInstructors(), teacherRoleId);
		insertClassrooms(conn, SEED_DATA.getClassrooms());

		// Seed Sections (Student Groups)
		int defaultSectionId = insertSections(conn, SEED_DATA.getSections());

		// If no sections seeded, create a default one
		if (defaultSectionId == -1) {
			defaultSectionId = createDefaultSection(conn);
		}

		for (CourseSeed courseSeed : SEED_DATA.getCourses()) {
			insertCourseSeed(conn, courseSeed, defaultSectionId);
		}
		System.out.println("Seeded courses and schedules.");
	}

	private static void seedPermissions(Connection conn) throws SQLException {
		String sql =
			"INSERT INTO permissions (code, name, description, category) VALUES (?, ?, ?, ?)";

		// Define all permissions
		String[][] permissions = {
			// Dashboard
			{
				Permissions.DASHBOARD_VIEW,
				"View Dashboard",
				"Access to view the dashboard",
				"Dashboard",
			},
			// Classroom
			{
				Permissions.CLASSROOM_VIEW,
				"View Classrooms",
				"Access to view classrooms",
				"Classroom",
			},
			{
				Permissions.CLASSROOM_ADD,
				"Add Classroom",
				"Permission to add new classrooms",
				"Classroom",
			},
			{
				Permissions.CLASSROOM_EDIT,
				"Edit Classroom",
				"Permission to edit classrooms",
				"Classroom",
			},
			{
				Permissions.CLASSROOM_DELETE,
				"Delete Classroom",
				"Permission to delete classrooms",
				"Classroom",
			},
			// Course
			{
				Permissions.COURSE_VIEW,
				"View Courses",
				"Access to view courses",
				"Course",
			},
			{
				Permissions.COURSE_ADD,
				"Add Course",
				"Permission to add new courses",
				"Course",
			},
			{
				Permissions.COURSE_EDIT,
				"Edit Course",
				"Permission to edit courses",
				"Course",
			},
			{
				Permissions.COURSE_DELETE,
				"Delete Course",
				"Permission to delete courses",
				"Course",
			},
			// Section
			{
				Permissions.SECTION_VIEW,
				"View Sections",
				"Access to view sections",
				"Section",
			},
			{
				Permissions.SECTION_ADD,
				"Add Section",
				"Permission to add new sections",
				"Section",
			},
			{
				Permissions.SECTION_EDIT,
				"Edit Section",
				"Permission to edit sections",
				"Section",
			},
			{
				Permissions.SECTION_DELETE,
				"Delete Section",
				"Permission to delete sections",
				"Section",
			},
			// Student
			{
				Permissions.STUDENT_VIEW,
				"View Students",
				"Access to view students",
				"Student",
			},
			{
				Permissions.STUDENT_ADD,
				"Add Student",
				"Permission to add new students",
				"Student",
			},
			{
				Permissions.STUDENT_EDIT,
				"Edit Student",
				"Permission to edit students",
				"Student",
			},
			{
				Permissions.STUDENT_DELETE,
				"Delete Student",
				"Permission to delete students",
				"Student",
			},
			// Schedule
			{
				Permissions.SCHEDULE_VIEW,
				"View Schedule",
				"Access to view the schedule",
				"Schedule",
			},
			{
				Permissions.SCHEDULE_ADD,
				"Add Schedule",
				"Permission to add new schedule entries",
				"Schedule",
			},
			{
				Permissions.SCHEDULE_EDIT,
				"Edit Schedule",
				"Permission to edit schedule entries",
				"Schedule",
			},
			{
				Permissions.SCHEDULE_DELETE,
				"Delete Schedule",
				"Permission to delete schedule entries",
				"Schedule",
			},
			// User
			{
				Permissions.USER_VIEW,
				"View Users",
				"Access to view users",
				"User",
			},
			{
				Permissions.USER_ADD,
				"Add User",
				"Permission to add new users",
				"User",
			},
			{
				Permissions.USER_EDIT,
				"Edit User",
				"Permission to edit users",
				"User",
			},
			{
				Permissions.USER_DELETE,
				"Delete User",
				"Permission to delete users",
				"User",
			},
			// Role
			{
				Permissions.ROLE_VIEW,
				"View Roles",
				"Access to view roles",
				"Role",
			},
			{
				Permissions.ROLE_ADD,
				"Add Role",
				"Permission to add new roles",
				"Role",
			},
			{
				Permissions.ROLE_EDIT,
				"Edit Role",
				"Permission to edit roles",
				"Role",
			},
			{
				Permissions.ROLE_DELETE,
				"Delete Role",
				"Permission to delete roles",
				"Role",
			},
			// Special
			{
				Permissions.IS_TEACHER,
				"Is Teacher",
				"Identifies the user as a teacher/instructor",
				"Special",
			},
		};

		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			for (String[] perm : permissions) {
				pstmt.setString(1, perm[0]);
				pstmt.setString(2, perm[1]);
				pstmt.setString(3, perm[2]);
				pstmt.setString(4, perm[3]);
				pstmt.executeUpdate();
			}
		}
		System.out.println("Seeded permissions.");
	}

	private static int seedAdminRole(Connection conn) throws SQLException {
		// Create admin role
		String sqlRole = "INSERT INTO roles (name, description) VALUES (?, ?)";
		int roleId = -1;
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				sqlRole,
				Statement.RETURN_GENERATED_KEYS
			)
		) {
			pstmt.setString(1, "Admin");
			pstmt.setString(
				2,
				"Full system administrator with all permissions"
			);
			pstmt.executeUpdate();
			try (ResultSet rs = pstmt.getGeneratedKeys()) {
				if (rs.next()) {
					roleId = rs.getInt(1);
				}
			}
		}

		// Assign all permissions to admin role
		if (roleId > 0) {
			String sqlAssign =
				"INSERT INTO role_permissions (role_id, permission_id) SELECT ?, id FROM permissions";
			try (PreparedStatement pstmt = conn.prepareStatement(sqlAssign)) {
				pstmt.setInt(1, roleId);
				pstmt.executeUpdate();
			}
		}
		System.out.println("Seeded admin role.");
		return roleId;
	}

	private static void seedAdminUser(Connection conn, int roleId)
		throws SQLException {
		String sql =
			"INSERT INTO users (username, password_hash, display_name, active, role_id) VALUES (?, ?, ?, ?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setString(1, "admin");
			pstmt.setString(2, AuthService.hashPassword("admin"));
			pstmt.setString(3, "Administrator");
			pstmt.setInt(4, 1);
			if (roleId > 0) {
				pstmt.setInt(5, roleId);
			} else {
				pstmt.setNull(5, java.sql.Types.INTEGER);
			}
			pstmt.executeUpdate();
		}
		System.out.println(
			"Seeded admin user (username: admin, password: admin)."
		);
	}

	private static int seedTeacherRole(Connection conn) throws SQLException {
		String sqlRole = "INSERT INTO roles (name, description) VALUES (?, ?)";
		int roleId = -1;
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				sqlRole,
				Statement.RETURN_GENERATED_KEYS
			)
		) {
			pstmt.setString(1, "Teacher");
			pstmt.setString(2, "Instructor role");
			pstmt.executeUpdate();
			try (ResultSet rs = pstmt.getGeneratedKeys()) {
				if (rs.next()) {
					roleId = rs.getInt(1);
				}
			}
		}

		// Assign IS_TEACHER permission to Teacher role
		if (roleId > 0) {
			String sqlAssign =
				"INSERT INTO role_permissions (role_id, permission_id) " +
				"SELECT ?, id FROM permissions WHERE code = ?";
			try (PreparedStatement pstmt = conn.prepareStatement(sqlAssign)) {
				pstmt.setInt(1, roleId);
				pstmt.setString(2, Permissions.IS_TEACHER);
				pstmt.executeUpdate();
			}
		}

		System.out.println("Seeded teacher role.");
		return roleId;
	}

	private static int insertSections(
		Connection conn,
		List<SectionSeed> sections
	) throws SQLException {
		if (sections == null || sections.isEmpty()) return -1;

		String sql =
			"INSERT INTO sections (name, year_level, semester, color) VALUES (?, ?, ?, ?)";
		int firstId = -1;

		try (
			PreparedStatement pstmt = conn.prepareStatement(
				sql,
				Statement.RETURN_GENERATED_KEYS
			)
		) {
			for (SectionSeed section : sections) {
				pstmt.setString(1, section.getName());
				pstmt.setInt(2, section.getYearLevel());
				pstmt.setInt(3, section.getSemester());
				pstmt.setString(4, section.getColor());
				pstmt.executeUpdate();

				int sectionId = -1;
				try (ResultSet rs = pstmt.getGeneratedKeys()) {
					if (rs.next()) {
						sectionId = rs.getInt(1);
						if (firstId == -1) {
							firstId = sectionId;
						}
					}
				}

				if (sectionId != -1 && section.getStudents() != null) {
					insertStudents(conn, section.getStudents(), sectionId);
				}
			}
		}
		System.out.println("Seeded sections.");
		return firstId;
	}

	private static void insertStudents(
		Connection conn,
		List<scheduler.config.DefaultDataProvider.StudentSeed> students,
		int sectionId
	) throws SQLException {
		if (students == null || students.isEmpty()) return;
		String sql =
			"INSERT INTO students (student_id, name, year_level, section_id) VALUES (?, ?, ?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			for (scheduler.config.DefaultDataProvider.StudentSeed student : students) {
				pstmt.setString(1, student.getStudentId());
				pstmt.setString(2, student.getName());
				pstmt.setInt(3, 0); // Default year level for student if not specified, or derive from section
				pstmt.setInt(4, sectionId);
				pstmt.executeUpdate();
			}
		}
	}

	private static int createDefaultSection(Connection conn)
		throws SQLException {
		String sql =
			"INSERT INTO sections (name, year_level, semester) VALUES ('Default Section', 1, 1)";
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				sql,
				Statement.RETURN_GENERATED_KEYS
			)
		) {
			pstmt.executeUpdate();
			try (ResultSet rs = pstmt.getGeneratedKeys()) {
				if (rs.next()) {
					return rs.getInt(1);
				}
			}
		}
		return -1;
	}

	private static void insertInstructors(
		Connection conn,
		List<scheduler.config.DefaultDataProvider.InstructorSeed> instructors,
		int roleId
	) throws SQLException {
		if (instructors == null || instructors.isEmpty()) {
			return;
		}
		String sql =
			"INSERT INTO users (username, password_hash, display_name, active, role_id) VALUES (?, ?, ?, ?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			for (scheduler.config.DefaultDataProvider.InstructorSeed instructor : instructors) {
				pstmt.setString(1, instructor.getUsername());
				pstmt.setString(2, AuthService.hashPassword("password")); // Default password
				pstmt.setString(3, instructor.getName());
				pstmt.setInt(4, 1);
				if (roleId > 0) {
					pstmt.setInt(5, roleId);
				} else {
					pstmt.setNull(5, java.sql.Types.INTEGER);
				}
				pstmt.executeUpdate();
			}
		}
		System.out.println("Seeded instructors as users.");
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

	private static void insertCourseSeed(
		Connection conn,
		CourseSeed courseSeed,
		int defaultSectionId
	) throws SQLException {
		if (courseSeed == null) {
			return;
		}
		int instructorId = findInstructorId(conn, courseSeed.getInstructor());

		String sqlCourse =
			"INSERT INTO courses (name, size, color, instructor_id) VALUES (?, ?, ?, ?)";

		int courseId = -1;
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				sqlCourse,
				Statement.RETURN_GENERATED_KEYS
			)
		) {
			pstmt.setString(1, courseSeed.getName());
			pstmt.setInt(2, courseSeed.getSize());
			pstmt.setString(3, courseSeed.getColor());
			if (instructorId != -1) {
				pstmt.setInt(4, instructorId);
			} else {
				pstmt.setNull(4, java.sql.Types.INTEGER);
			}
			pstmt.executeUpdate();

			try (ResultSet rs = pstmt.getGeneratedKeys()) {
				if (rs.next()) {
					courseId = rs.getInt(1);
				}
			}
		}

		if (courseId == -1) {
			return;
		}

		insertSchedules(
			conn,
			courseId,
			defaultSectionId,
			courseSeed.getSchedules()
		);
	}

	private static void insertSchedules(
		Connection conn,
		int courseId,
		int defaultSectionId,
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
			// Use section from schedule if specified, otherwise use default
			int sectionId = defaultSectionId;
			if (schedule.getSection() != null && !schedule.getSection().isBlank()) {
				int foundSectionId = findSectionId(conn, schedule.getSection());
				if (foundSectionId != -1) {
					sectionId = foundSectionId;
				}
			}
			insertScheduleForDays(
				conn,
				courseId,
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
		int courseId,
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
			insertSchedule(conn, courseId, sectionId, roomId, 1, start, end);
		}
		if (days.contains("Th")) {
			insertSchedule(conn, courseId, sectionId, roomId, 4, start, end);
		}
		String tempDays = days.replace("Th", "");
		if (tempDays.contains("T")) {
			insertSchedule(conn, courseId, sectionId, roomId, 2, start, end);
		}
		if (days.contains("W")) {
			insertSchedule(conn, courseId, sectionId, roomId, 3, start, end);
		}
		if (days.contains("F")) {
			insertSchedule(conn, courseId, sectionId, roomId, 5, start, end);
		}
	}

	private static int findInstructorId(Connection conn, String instructorName)
		throws SQLException {
		if (instructorName == null || instructorName.isBlank()) {
			return -1;
		}
		// Look up in users table now
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				"SELECT id FROM users WHERE display_name = ?"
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

	private static int findSectionId(Connection conn, String sectionName)
		throws SQLException {
		if (sectionName == null || sectionName.isBlank()) {
			return -1;
		}
		try (
			PreparedStatement pstmt = conn.prepareStatement(
				"SELECT id FROM sections WHERE name = ?"
			)
		) {
			pstmt.setString(1, sectionName);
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
		int courseId,
		int sectionId,
		int roomId,
		int day,
		int start,
		int end
	) throws SQLException {
		String sql =
			"INSERT INTO schedules (course_id, section_id, classroom_id, day_of_week, start_time, end_time) VALUES (?, ?, ?, ?, ?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setInt(1, courseId);
			pstmt.setInt(2, sectionId);
			pstmt.setInt(3, roomId);
			pstmt.setInt(4, day);
			pstmt.setInt(5, start);
			pstmt.setInt(6, end);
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
