package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Section;

public class SectionDAO {

	public void insert(Section section) throws SQLException {
		String sql =
			"INSERT INTO sections(name, size, duration_minutes, color, instructor_id, required_room_type) VALUES(?, ?, ?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, section.getName());
			pstmt.setInt(2, section.getSize());
			pstmt.setInt(3, section.getDurationMinutes());
			pstmt.setString(4, section.getColor());
			if (section.getInstructorId() > 0) {
				pstmt.setInt(5, section.getInstructorId());
			} else {
				pstmt.setNull(5, Types.INTEGER);
			}
			pstmt.setString(6, section.getRequiredRoomType());
			pstmt.executeUpdate();
		}
	}

	public List<Section> findAll() throws SQLException {
		String sql =
			"SELECT id, name, size, duration_minutes, color, instructor_id, required_room_type FROM sections";
		List<Section> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(
					new Section(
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
		String sql = "DELETE FROM sections WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	public Section findById(int id) throws SQLException {
		String sql =
			"SELECT id, name, size, duration_minutes, color, instructor_id, required_room_type FROM sections WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return new Section(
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

	public void update(Section section) throws SQLException {
		String sql =
			"UPDATE sections SET name = ?, size = ?, duration_minutes = ?, color = ?, instructor_id = ?, required_room_type = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, section.getName());
			pstmt.setInt(2, section.getSize());
			pstmt.setInt(3, section.getDurationMinutes());
			pstmt.setString(4, section.getColor());
			if (section.getInstructorId() > 0) {
				pstmt.setInt(5, section.getInstructorId());
			} else {
				pstmt.setNull(5, Types.INTEGER);
			}
			pstmt.setString(6, section.getRequiredRoomType());
			pstmt.setInt(7, section.getId());
			pstmt.executeUpdate();
		}
	}
}
