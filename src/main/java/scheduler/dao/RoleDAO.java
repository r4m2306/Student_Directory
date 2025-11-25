package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Permission;
import scheduler.model.Role;

public class RoleDAO {

	private final PermissionDAO permissionDAO = new PermissionDAO();

	public void insert(Role role) throws SQLException {
		String sql = "INSERT INTO roles(name, description) VALUES(?, ?)";

		try (Connection conn = DatabaseManager.connect()) {
			conn.setAutoCommit(false);
			try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
				pstmt.setString(1, role.getName());
				pstmt.setString(2, role.getDescription());
				pstmt.executeUpdate();

				try (ResultSet rs = pstmt.getGeneratedKeys()) {
					if (rs.next()) {
						role.setId(rs.getInt(1));
					}
				}
			}
			// Insert role permissions
			insertRolePermissions(conn, role.getId(), role.getPermissions());
			conn.commit();
		}
	}

	public List<Role> findAll() throws SQLException {
		String sql = "SELECT id, name, description FROM roles ORDER BY name";
		List<Role> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				Role role = mapRow(rs);
				role.setPermissions(findRolePermissions(conn, role.getId()));
				list.add(role);
			}
		}
		return list;
	}

	public Role findById(int id) throws SQLException {
		String sql = "SELECT id, name, description FROM roles WHERE id = ?";
		try (Connection conn = DatabaseManager.connect()) {
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setInt(1, id);
				try (ResultSet rs = pstmt.executeQuery()) {
					if (rs.next()) {
						Role role = mapRow(rs);
						role.setPermissions(findRolePermissions(conn, role.getId()));
						return role;
					}
				}
			}
		}
		return null;
	}

	public Role findByName(String name) throws SQLException {
		String sql = "SELECT id, name, description FROM roles WHERE name = ?";
		try (Connection conn = DatabaseManager.connect()) {
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setString(1, name);
				try (ResultSet rs = pstmt.executeQuery()) {
					if (rs.next()) {
						Role role = mapRow(rs);
						role.setPermissions(findRolePermissions(conn, role.getId()));
						return role;
					}
				}
			}
		}
		return null;
	}

	public void update(Role role) throws SQLException {
		String sql = "UPDATE roles SET name = ?, description = ? WHERE id = ?";

		try (Connection conn = DatabaseManager.connect()) {
			conn.setAutoCommit(false);
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setString(1, role.getName());
				pstmt.setString(2, role.getDescription());
				pstmt.setInt(3, role.getId());
				pstmt.executeUpdate();
			}
			// Update permissions: delete all and re-insert
			deleteRolePermissions(conn, role.getId());
			insertRolePermissions(conn, role.getId(), role.getPermissions());
			conn.commit();
		}
	}

	public void delete(int id) throws SQLException {
		try (Connection conn = DatabaseManager.connect()) {
			conn.setAutoCommit(false);
			// Delete role permissions first
			deleteRolePermissions(conn, id);
			// Delete role
			String sql = "DELETE FROM roles WHERE id = ?";
			try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
				pstmt.setInt(1, id);
				pstmt.executeUpdate();
			}
			conn.commit();
		}
	}

	private void insertRolePermissions(Connection conn, int roleId, List<Permission> permissions) throws SQLException {
		if (permissions == null || permissions.isEmpty()) {
			return;
		}
		String sql = "INSERT INTO role_permissions(role_id, permission_id) VALUES(?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			for (Permission permission : permissions) {
				pstmt.setInt(1, roleId);
				pstmt.setInt(2, permission.getId());
				pstmt.addBatch();
			}
			pstmt.executeBatch();
		}
	}

	private void deleteRolePermissions(Connection conn, int roleId) throws SQLException {
		String sql = "DELETE FROM role_permissions WHERE role_id = ?";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setInt(1, roleId);
			pstmt.executeUpdate();
		}
	}

	private List<Permission> findRolePermissions(Connection conn, int roleId) throws SQLException {
		String sql = "SELECT p.id, p.code, p.name, p.description, p.category " +
			"FROM permissions p " +
			"INNER JOIN role_permissions rp ON p.id = rp.permission_id " +
			"WHERE rp.role_id = ? " +
			"ORDER BY p.category, p.name";
		List<Permission> permissions = new ArrayList<>();

		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setInt(1, roleId);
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

	private Role mapRow(ResultSet rs) throws SQLException {
		return new Role(
			rs.getInt("id"),
			rs.getString("name"),
			rs.getString("description")
		);
	}
}
