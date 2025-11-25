package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Course;

public class CourseDAO {

	public void insert(Course course) throws SQLException {
		String sql =
			"INSERT INTO courses(name, size, color, instructor_id, required_room_type) VALUES(?, ?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, course.getName());
			pstmt.setInt(2, course.getSize());
			pstmt.setString(3, course.getColor());
			if (course.getInstructor() != null) {
				pstmt.setInt(4, course.getInstructor().getId());
			} else {
				pstmt.setNull(4, Types.INTEGER);
			}
			pstmt.setString(5, course.getRequiredRoomType());
			pstmt.executeUpdate();
		}
	}

	public List<Course> findAll() throws SQLException {
		String sql =
			"SELECT c.id, c.name, c.size, c.color, c.instructor_id, c.required_room_type, " +
			"u.id as u_id, u.username, u.display_name " +
			"FROM courses c " +
			"LEFT JOIN users u ON c.instructor_id = u.id";
		List<Course> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				scheduler.model.User instructor = null;
				rs.getInt("instructor_id"); // Check if null
				if (!rs.wasNull()) {
					int userId = rs.getInt("u_id");
					if (userId > 0) {
						instructor = new scheduler.model.User();
						instructor.setId(userId);
						instructor.setUsername(rs.getString("username"));
						instructor.setDisplayName(rs.getString("display_name"));
					}
				}

				list.add(
					new Course(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("size"),
						rs.getString("color"),
						instructor,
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
			"SELECT c.id, c.name, c.size, c.color, c.instructor_id, c.required_room_type, " +
			"u.id as u_id, u.username, u.display_name " +
			"FROM courses c " +
			"LEFT JOIN users u ON c.instructor_id = u.id " +
			"WHERE c.id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					scheduler.model.User instructor = null;
					rs.getInt("instructor_id");
					if (!rs.wasNull()) {
						int userId = rs.getInt("u_id");
						if (userId > 0) {
							instructor = new scheduler.model.User();
							instructor.setId(userId);
							instructor.setUsername(rs.getString("username"));
							instructor.setDisplayName(
								rs.getString("display_name")
							);
						}
					}

					return new Course(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("size"),
						rs.getString("color"),
						instructor,
						rs.getString("required_room_type")
					);
				}
			}
		}
		return null;
	}

	public void update(Course course) throws SQLException {
		String sql =
			"UPDATE courses SET name = ?, size = ?, color = ?, instructor_id = ?, required_room_type = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, course.getName());
			pstmt.setInt(2, course.getSize());
			pstmt.setString(3, course.getColor());
			if (course.getInstructor() != null) {
				pstmt.setInt(4, course.getInstructor().getId());
			} else {
				pstmt.setNull(4, Types.INTEGER);
			}
			pstmt.setString(5, course.getRequiredRoomType());
			pstmt.setInt(6, course.getId());
			pstmt.executeUpdate();
		}
	}
}
