package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Classroom;
import scheduler.model.Schedule;
import scheduler.model.Section;

public class ScheduleDAO {

	public void insert(Schedule schedule) throws SQLException {
		String sql =
			"INSERT INTO schedules(section_id, classroom_id, day_of_week, start_time, end_time) VALUES(?, ?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, schedule.getSectionId());
			pstmt.setInt(2, schedule.getClassroomId());
			pstmt.setInt(3, schedule.getDayOfWeek());
			pstmt.setInt(4, schedule.getStartTime());
			pstmt.setInt(5, schedule.getEndTime());
			pstmt.executeUpdate();
		}
	}

	public List<Schedule> findAll() throws SQLException {
		String sql =
			"SELECT s.id, s.section_id, s.classroom_id, s.day_of_week, s.start_time, s.end_time, " +
			"sec.name as sec_name, sec.size as sec_size, sec.color as sec_color, " +
			"c.name as c_name, c.capacity as c_capacity, c.room_type as c_room_type, " +
			"c.building as c_building, c.status as c_status, c.utilization as c_utilization " +
			"FROM schedules s " +
			"JOIN sections sec ON s.section_id = sec.id " +
			"JOIN classrooms c ON s.classroom_id = c.id";

		List<Schedule> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				Schedule schedule = new Schedule(
					rs.getInt("id"),
					rs.getInt("section_id"),
					rs.getInt("classroom_id"),
					rs.getInt("day_of_week"),
					rs.getInt("start_time"),
					rs.getInt("end_time")
				);

				Section section = new Section(
					rs.getInt("section_id"),
					rs.getString("sec_name"),
					rs.getInt("sec_size"),
					60, // Duration not in query, defaulting
					rs.getString("sec_color"),
					0, // Instructor ID not in query
					null // Required room type not in query
				);
				Classroom classroom = new Classroom(
					rs.getInt("classroom_id"),
					rs.getString("c_name"),
					rs.getInt("c_capacity"),
					rs.getString("c_room_type"),
					rs.getString("c_building"),
					rs.getString("c_status"),
					rs.getString("c_utilization")
				);

				schedule.setSection(section);
				schedule.setClassroom(classroom);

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
			"JOIN sections sec ON s.section_id = sec.id " +
			"WHERE sec.instructor_id = ?";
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
}
