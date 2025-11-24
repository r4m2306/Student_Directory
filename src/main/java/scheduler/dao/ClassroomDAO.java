package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Classroom;

public class ClassroomDAO {

	public void insert(Classroom classroom) throws SQLException {
		String sql =
			"INSERT INTO classrooms(name, capacity, room_type) VALUES(?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, classroom.getName());
			pstmt.setInt(2, classroom.getCapacity());
			pstmt.setString(3, classroom.getRoomType());
			pstmt.executeUpdate();
		}
	}

	public List<Classroom> findAll() throws SQLException {
		String sql = "SELECT id, name, capacity, room_type FROM classrooms";
		List<Classroom> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(
					new Classroom(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("capacity"),
						rs.getString("room_type")
					)
				);
			}
		}
		return list;
	}

	public void delete(int id) throws SQLException {
		String sql = "DELETE FROM classrooms WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	public Classroom findById(int id) throws SQLException {
		String sql =
			"SELECT id, name, capacity, room_type FROM classrooms WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return new Classroom(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("capacity"),
						rs.getString("room_type")
					);
				}
			}
		}
		return null;
	}

	public void update(Classroom classroom) throws SQLException {
		String sql =
			"UPDATE classrooms SET name = ?, capacity = ?, room_type = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, classroom.getName());
			pstmt.setInt(2, classroom.getCapacity());
			pstmt.setString(3, classroom.getRoomType());
			pstmt.setInt(4, classroom.getId());
			pstmt.executeUpdate();
		}
	}
}
