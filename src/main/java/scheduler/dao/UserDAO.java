package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.User;

public class UserDAO {

	public void insert(User user) throws SQLException {
		String sql =
			"INSERT INTO users(name, role, department, email) VALUES(?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, user.getName());
			pstmt.setString(2, user.getRole());
			pstmt.setString(3, user.getDepartment());
			pstmt.setString(4, user.getEmail());
			pstmt.executeUpdate();
		}
	}

	public List<User> findAll() throws SQLException {
		String sql = "SELECT id, name, role, department, email FROM users";
		List<User> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(
					new User(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getString("role"),
						rs.getString("department"),
						rs.getString("email")
					)
				);
			}
		}
		return list;
	}

	public void delete(int id) throws SQLException {
		String sql = "DELETE FROM users WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	public User findById(int id) throws SQLException {
		String sql =
			"SELECT id, name, role, department, email FROM users WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return new User(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getString("role"),
						rs.getString("department"),
						rs.getString("email")
					);
				}
			}
		}
		return null;
	}

	public void update(User user) throws SQLException {
		String sql =
			"UPDATE users SET name = ?, role = ?, department = ?, email = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, user.getName());
			pstmt.setString(2, user.getRole());
			pstmt.setString(3, user.getDepartment());
			pstmt.setString(4, user.getEmail());
			pstmt.setInt(5, user.getId());
			pstmt.executeUpdate();
		}
	}
}
