package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Permission;

public class PermissionDAO {

	public void insert(Permission permission) throws SQLException {
		String sql = "INSERT INTO permissions(code, name, description, category) VALUES(?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)
		) {
			pstmt.setString(1, permission.getCode());
			pstmt.setString(2, permission.getName());
			pstmt.setString(3, permission.getDescription());
			pstmt.setString(4, permission.getCategory());
			pstmt.executeUpdate();

			try (ResultSet rs = pstmt.getGeneratedKeys()) {
				if (rs.next()) {
					permission.setId(rs.getInt(1));
				}
			}
		}
	}

	public List<Permission> findAll() throws SQLException {
		String sql = "SELECT id, code, name, description, category FROM permissions ORDER BY category, name";
		List<Permission> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(mapRow(rs));
			}
		}
		return list;
	}

	public Permission findById(int id) throws SQLException {
		String sql = "SELECT id, code, name, description, category FROM permissions WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return mapRow(rs);
				}
			}
		}
		return null;
	}

	public Permission findByCode(String code) throws SQLException {
		String sql = "SELECT id, code, name, description, category FROM permissions WHERE code = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, code);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return mapRow(rs);
				}
			}
		}
		return null;
	}

	public List<Permission> findByCategory(String category) throws SQLException {
		String sql = "SELECT id, code, name, description, category FROM permissions WHERE category = ? ORDER BY name";
		List<Permission> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, category);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					list.add(mapRow(rs));
				}
			}
		}
		return list;
	}

	public void update(Permission permission) throws SQLException {
		String sql = "UPDATE permissions SET code = ?, name = ?, description = ?, category = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, permission.getCode());
			pstmt.setString(2, permission.getName());
			pstmt.setString(3, permission.getDescription());
			pstmt.setString(4, permission.getCategory());
			pstmt.setInt(5, permission.getId());
			pstmt.executeUpdate();
		}
	}

	public void delete(int id) throws SQLException {
		String sql = "DELETE FROM permissions WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	private Permission mapRow(ResultSet rs) throws SQLException {
		return new Permission(
			rs.getInt("id"),
			rs.getString("code"),
			rs.getString("name"),
			rs.getString("description"),
			rs.getString("category")
		);
	}
}
