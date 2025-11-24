package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Course;

public class CourseDAO {

	public void insert(Course course) throws SQLException {
		String sql =
			"INSERT INTO courses(name, size, duration_minutes, color, instructor_id, required_room_type) VALUES(?, ?, ?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, course.getName());
			pstmt.setInt(2, course.getSize());
			pstmt.setInt(3, course.getDurationMinutes());
			pstmt.setString(4, course.getColor());
			if (course.getInstructorId() > 0) {
				pstmt.setInt(5, course.getInstructorId());
			} else {
				pstmt.setNull(5, Types.INTEGER);
			}
			pstmt.setString(6, course.getRequiredRoomType());
			pstmt.executeUpdate();
		}
	}

	public List<Course> findAll() throws SQLException {
		String sql =
			"SELECT id, name, size, duration_minutes, color, instructor_id, required_room_type FROM courses";
		List<Course> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(
					new Course(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("size"),
						rs.getInt("duration_minutes"),
						rs.getString("color"),
						rs.getInt("instructor_id"),
						rs.getString("required_room_type")
					)
				);
			}
		}
		return list;
	}

	public void delete(int id) throws SQLException {
		String sql = "DELETE FROM courses WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	public Course findById(int id) throws SQLException {
		String sql =
			"SELECT id, name, size, duration_minutes, color, instructor_id, required_room_type FROM courses WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return new Course(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("size"),
						rs.getInt("duration_minutes"),
						rs.getString("color"),
						rs.getInt("instructor_id"),
						rs.getString("required_room_type")
					);
				}
			}
		}
		return null;
	}

	public void update(Course course) throws SQLException {
		String sql =
			"UPDATE courses SET name = ?, size = ?, duration_minutes = ?, color = ?, instructor_id = ?, required_room_type = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, course.getName());
			pstmt.setInt(2, course.getSize());
			pstmt.setInt(3, course.getDurationMinutes());
			pstmt.setString(4, course.getColor());
			if (course.getInstructorId() > 0) {
				pstmt.setInt(5, course.getInstructorId());
			} else {
				pstmt.setNull(5, Types.INTEGER);
			}
			pstmt.setString(6, course.getRequiredRoomType());
			pstmt.setInt(7, course.getId());
			pstmt.executeUpdate();
		}
	}
}
