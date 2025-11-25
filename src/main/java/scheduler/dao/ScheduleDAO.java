package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Classroom;
import scheduler.model.Course;
import scheduler.model.Schedule;
import scheduler.model.Section;

public class ScheduleDAO {

	public void insert(Schedule schedule) throws SQLException {
		String sql =
			"INSERT INTO schedules(course_id, section_id, classroom_id, day_of_week, start_time, end_time) VALUES(?, ?, ?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, schedule.getCourseId());
			if (schedule.getSectionId() > 0) {
				pstmt.setInt(2, schedule.getSectionId());
			} else {
				pstmt.setNull(2, Types.INTEGER);
			}
			pstmt.setInt(3, schedule.getClassroomId());
			pstmt.setInt(4, schedule.getDayOfWeek());
			pstmt.setInt(5, schedule.getStartTime());
			pstmt.setInt(6, schedule.getEndTime());
			pstmt.executeUpdate();
		}
	}

	public List<Schedule> findAll() throws SQLException {
		String sql =
			"SELECT s.id, s.course_id, s.section_id, s.classroom_id, s.day_of_week, s.start_time, s.end_time, " +
			"c.name as c_name, c.size as c_size, c.color as c_color, c.instructor_id as c_instructor_id, " +
			"u.id as u_id, u.username as u_username, u.display_name as u_display_name, " +
			"sec.name as sec_name, sec.year_level as sec_year_level, sec.semester as sec_semester, " +
			"cl.name as cl_name, cl.capacity as cl_capacity, cl.room_type as cl_room_type, " +
			"cl.building as cl_building, cl.status as cl_status, cl.utilization as cl_utilization " +
			"FROM schedules s " +
			"JOIN courses c ON s.course_id = c.id " +
			"LEFT JOIN users u ON c.instructor_id = u.id " +
			"LEFT JOIN sections sec ON s.section_id = sec.id " +
			"JOIN classrooms cl ON s.classroom_id = cl.id";

		List<Schedule> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				Schedule schedule = new Schedule(
					rs.getInt("id"),
					rs.getInt("course_id"),
					rs.getInt("section_id"),
					rs.getInt("classroom_id"),
					rs.getInt("day_of_week"),
					rs.getInt("start_time"),
					rs.getInt("end_time")
				);

				scheduler.model.User instructor = null;
				int instructorId = rs.getInt("c_instructor_id");
				if (!rs.wasNull()) {
					instructor = new scheduler.model.User();
					instructor.setId(rs.getInt("u_id"));
					instructor.setUsername(rs.getString("u_username"));
					instructor.setDisplayName(rs.getString("u_display_name"));
				}

				Course course = new Course(
					rs.getInt("course_id"),
					rs.getString("c_name"),
					rs.getInt("c_size"),
					rs.getString("c_color"),
					instructor,
					null // Required room type not in query
				);

				Section section = null;
				if (rs.getInt("section_id") > 0) {
					section = new Section(
						rs.getInt("section_id"),
						rs.getString("sec_name"),
						rs.getInt("sec_year_level"),
						rs.getInt("sec_semester")
					);
				}

				Classroom classroom = new Classroom(
					rs.getInt("classroom_id"),
					rs.getString("cl_name"),
					rs.getInt("cl_capacity"),
					rs.getString("cl_room_type"),
					rs.getString("cl_building"),
					rs.getString("cl_status"),
					rs.getString("cl_utilization")
				);

				schedule.setCourse(course);
				schedule.setSection(section);
				schedule.setClassroom(classroom);
				schedule.setInstructor(instructor);

				list.add(schedule);
			}
		}
		return list;
	}

	public List<Schedule> findByClassroom(int classroomId) throws SQLException {
		String sql = "SELECT * FROM schedules WHERE classroom_id = ?";
		List<Schedule> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, classroomId);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					list.add(
						new Schedule(
							rs.getInt("id"),
							rs.getInt("course_id"),
							rs.getInt("section_id"),
							rs.getInt("classroom_id"),
							rs.getInt("day_of_week"),
							rs.getInt("start_time"),
							rs.getInt("end_time")
						)
					);
				}
			}
		}
		return list;
	}

	public List<Schedule> findBySection(int sectionId) throws SQLException {
		String sql = "SELECT * FROM schedules WHERE section_id = ?";
		List<Schedule> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, sectionId);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					list.add(
						new Schedule(
							rs.getInt("id"),
							rs.getInt("course_id"),
							rs.getInt("section_id"),
							rs.getInt("classroom_id"),
							rs.getInt("day_of_week"),
							rs.getInt("start_time"),
							rs.getInt("end_time")
						)
					);
				}
			}
		}
		return list;
	}

	public List<Schedule> findByCourse(int courseId) throws SQLException {
		String sql = "SELECT * FROM schedules WHERE course_id = ?";
		List<Schedule> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, courseId);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					list.add(
						new Schedule(
							rs.getInt("id"),
							rs.getInt("course_id"),
							rs.getInt("section_id"),
							rs.getInt("classroom_id"),
							rs.getInt("day_of_week"),
							rs.getInt("start_time"),
							rs.getInt("end_time")
						)
					);
				}
			}
		}
		return list;
	}

	public List<Schedule> findByInstructor(int instructorId)
		throws SQLException {
		String sql =
			"SELECT s.* FROM schedules s " +
			"JOIN courses c ON s.course_id = c.id " +
			"WHERE c.instructor_id = ?";
		List<Schedule> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, instructorId);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					list.add(
						new Schedule(
							rs.getInt("id"),
							rs.getInt("course_id"),
							rs.getInt("section_id"),
							rs.getInt("classroom_id"),
							rs.getInt("day_of_week"),
							rs.getInt("start_time"),
							rs.getInt("end_time")
						)
					);
				}
			}
		}
		return list;
	}

	public void delete(int id) throws SQLException {
		String sql = "DELETE FROM schedules WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	public void updateEndTime(int scheduleId, int newEndTime)
		throws SQLException {
		String sql = "UPDATE schedules SET end_time = ? WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, newEndTime);
			pstmt.setInt(2, scheduleId);
			pstmt.executeUpdate();
		}
	}
}
