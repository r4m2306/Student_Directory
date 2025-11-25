package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Permission;
import scheduler.model.Role;
import scheduler.model.User;

public class UserDAO {

	private final RoleDAO roleDAO = new RoleDAO();

	public void insert(User user) throws SQLException {
		String sql = "INSERT INTO users(username, password_hash, display_name, active, role_id) VALUES(?, ?, ?, ?, ?)";

		try (Connection conn = DatabaseManager.connect()) {
			conn.setAutoCommit(false);
			try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
				pstmt.setString(1, user.getUsername());
				pstmt.setString(2, user.getPasswordHash());
				pstmt.setString(3, user.getDisplayName());
				pstmt.setInt(4, user.isActive() ? 1 : 0);
				if (user.getRole() != null && user.getRole().getId() > 0) {
					pstmt.setInt(5, user.getRole().getId());
				} else {
					pstmt.setNull(5, Types.INTEGER);
				}
				pstmt.executeUpdate();

				try (ResultSet rs = pstmt.getGeneratedKeys()) {
					if (rs.next()) {
						user.setId(rs.getInt(1));
					}
				}
			}
			// Insert direct permissions
			insertUserPermissions(conn, user.getId(), user.getDirectPermissions());
			conn.commit();
		}
	}

	public List<User> findAll() throws SQLException {
		String sql = "SELECT id, username, password_hash, display_name, active, role_id FROM users ORDER BY username";
		List<User> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				User user = mapRow(rs);
				loadUserRelations(conn, user, rs.getInt("role_id"));
				list.add(user);
			}
		}
		return list;
	}

	public User findById(int id) throws SQLException {
		String sql = "SELECT id, username, password_hash, display_name, active, role_id FROM users WHERE id = ?";
		try (Connection conn = DatabaseManager.connect()) {
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setInt(1, id);
				try (ResultSet rs = pstmt.executeQuery()) {
					if (rs.next()) {
						User user = mapRow(rs);
						loadUserRelations(conn, user, rs.getInt("role_id"));
						return user;
					}
				}
			}
		}
		return null;
	}

	public User findByUsername(String username) throws SQLException {
		String sql = "SELECT id, username, password_hash, display_name, active, role_id FROM users WHERE username = ?";
		try (Connection conn = DatabaseManager.connect()) {
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setString(1, username);
				try (ResultSet rs = pstmt.executeQuery()) {
					if (rs.next()) {
						User user = mapRow(rs);
						loadUserRelations(conn, user, rs.getInt("role_id"));
						return user;
					}
				}
			}
		}
		return null;
	}

	public void update(User user) throws SQLException {
		String sql = "UPDATE users SET username = ?, password_hash = ?, display_name = ?, active = ?, role_id = ? WHERE id = ?";

		try (Connection conn = DatabaseManager.connect()) {
			conn.setAutoCommit(false);
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setString(1, user.getUsername());
				pstmt.setString(2, user.getPasswordHash());
				pstmt.setString(3, user.getDisplayName());
				pstmt.setInt(4, user.isActive() ? 1 : 0);
				if (user.getRole() != null && user.getRole().getId() > 0) {
					pstmt.setInt(5, user.getRole().getId());
				} else {
					pstmt.setNull(5, Types.INTEGER);
				}
				pstmt.setInt(6, user.getId());
				pstmt.executeUpdate();
			}
			// Update permissions: delete all and re-insert
			deleteUserPermissions(conn, user.getId());
			insertUserPermissions(conn, user.getId(), user.getDirectPermissions());
			conn.commit();
		}
	}

	public void updatePassword(int userId, String newPasswordHash) throws SQLException {
		String sql = "UPDATE users SET password_hash = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, newPasswordHash);
			pstmt.setInt(2, userId);
			pstmt.executeUpdate();
		}
	}

	public void delete(int id) throws SQLException {
		try (Connection conn = DatabaseManager.connect()) {
			conn.setAutoCommit(false);
			// Delete user permissions first
			deleteUserPermissions(conn, id);
			// Delete user
			String sql = "DELETE FROM users WHERE id = ?";
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setInt(1, id);
				pstmt.executeUpdate();
			}
			conn.commit();
		}
	}

	public List<User> findByRoleId(int roleId) throws SQLException {
		String sql = "SELECT id, username, password_hash, display_name, active, role_id FROM users WHERE role_id = ? ORDER BY username";
		List<User> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, roleId);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					User user = mapRow(rs);
					loadUserRelations(conn, user, roleId);
					list.add(user);
				}
			}
		}
		return list;
	}

	public List<User> findByPermission(String permissionCode) throws SQLException {
		String sql = "SELECT DISTINCT u.id, u.username, u.password_hash, u.display_name, u.active, u.role_id " +
			"FROM users u " +
			"LEFT JOIN user_permissions up ON u.id = up.user_id " +
			"LEFT JOIN permissions p1 ON up.permission_id = p1.id " +
			"LEFT JOIN roles r ON u.role_id = r.id " +
			"LEFT JOIN role_permissions rp ON r.id = rp.role_id " +
			"LEFT JOIN permissions p2 ON rp.permission_id = p2.id " +
			"WHERE p1.code = ? OR p2.code = ? " +
			"ORDER BY u.username";
		
		List<User> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, permissionCode);
			pstmt.setString(2, permissionCode);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					User user = mapRow(rs);
					loadUserRelations(conn, user, rs.getInt("role_id"));
					list.add(user);
				}
			}
		}
		return list;
	}

	private void loadUserRelations(Connection conn, User user, int roleId) throws SQLException {
		// Load role if exists
		if (roleId > 0) {
			user.setRole(roleDAO.findById(roleId));
		}
		// Load direct permissions
		user.setDirectPermissions(findUserPermissions(conn, user.getId()));
	}

	private void insertUserPermissions(Connection conn, int userId, List<Permission> permissions) throws SQLException {
		if (permissions == null || permissions.isEmpty()) {
			return;
		}
		String sql = "INSERT INTO user_permissions(user_id, permission_id) VALUES(?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			for (Permission permission : permissions) {
				pstmt.setInt(1, userId);
				pstmt.setInt(2, permission.getId());
				pstmt.addBatch();
			}
			pstmt.executeBatch();
		}
	}

	private void deleteUserPermissions(Connection conn, int userId) throws SQLException {
		String sql = "DELETE FROM user_permissions WHERE user_id = ?";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setInt(1, userId);
			pstmt.executeUpdate();
		}
	}

	private List<Permission> findUserPermissions(Connection conn, int userId) throws SQLException {
		String sql = "SELECT p.id, p.code, p.name, p.description, p.category " +
			"FROM permissions p " +
			"INNER JOIN user_permissions up ON p.id = up.permission_id " +
			"WHERE up.user_id = ? " +
			"ORDER BY p.category, p.name";
		List<Permission> permissions = new ArrayList<>();

		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setInt(1, userId);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					permissions.add(new Permission(
						rs.getInt("id"),
						rs.getString("code"),
						rs.getString("name"),
						rs.getString("description"),
						rs.getString("category")
					));
				}
			}
		}
		return permissions;
	}

	private User mapRow(ResultSet rs) throws SQLException {
		return new User(
			rs.getInt("id"),
			rs.getString("username"),
			rs.getString("password_hash"),
			rs.getString("display_name"),
			rs.getInt("active") == 1
		);
	}
}
