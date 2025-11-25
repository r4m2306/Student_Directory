package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Instructor;

public class InstructorDAO {

	public void insert(Instructor instructor) throws SQLException {
		String sql = "INSERT INTO instructors(name) VALUES(?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, instructor.getName());
			pstmt.executeUpdate();
		}
	}

	public List<Instructor> findAll() throws SQLException {
		String sql = "SELECT id, name FROM instructors";
		List<Instructor> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(new Instructor(rs.getInt("id"), rs.getString("name")));
			}
		}
		return list;
	}

	public Instructor findById(int id) throws SQLException {
		String sql = "SELECT id, name FROM instructors WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return new Instructor(
						rs.getInt("id"),
						rs.getString("name")
					);
				}
			}
		}
		return null;
	}
}
