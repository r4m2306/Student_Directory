package scheduler.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Represents a user in the system.
 * Users can have roles and individual permissions.
 */
public class User {

	private int id;
	private String username;
	private String passwordHash;
	private String displayName;
	private boolean active;
	private Role role;
	private List<Permission> directPermissions;

	public User() {
		this.active = true;
		this.directPermissions = new ArrayList<>();
	}

	public User(int id, String username, String passwordHash, String displayName, boolean active) {
		this.id = id;
		this.username = username;
		this.passwordHash = passwordHash;
		this.displayName = displayName;
		this.active = active;
		this.directPermissions = new ArrayList<>();
	}

	public User(String username, String passwordHash, String displayName) {
		this(0, username, passwordHash, displayName, true);
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public boolean isActive() {
		return active;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

	public Role getRole() {
		return role;
	}

	public void setRole(Role role) {
		this.role = role;
	}

	public List<Permission> getDirectPermissions() {
		return directPermissions;
	}

	public void setDirectPermissions(List<Permission> directPermissions) {
		this.directPermissions = directPermissions != null ? directPermissions : new ArrayList<>();
	}

	/**
	 * Gets all effective permissions for this user (from role + direct permissions).
	 */
	public Set<Permission> getEffectivePermissions() {
		Set<Permission> allPermissions = new HashSet<>();
		if (role != null) {
			allPermissions.addAll(role.getPermissions());
		}
		allPermissions.addAll(directPermissions);
		return allPermissions;
	}

	/**
	 * Checks if the user has a specific permission (either directly or through role).
	 */
	public boolean hasPermission(String permissionCode) {
		// Check direct permissions first
		boolean hasDirect = directPermissions.stream()
			.anyMatch(p -> p.getCode().equals(permissionCode));
		if (hasDirect) {
			return true;
		}
		// Check role permissions
		if (role != null) {
			return role.hasPermission(permissionCode);
		}
		return false;
	}

	public Map<String, Object> toMap() {
		Map<String, Object> map = new java.util.HashMap<>();
		map.put("username", username);
		map.put("passwordHash", passwordHash);
		map.put("displayName", displayName);
		map.put("active", active);
		if (role != null) {
			map.put("role", role.getName());
		}
		if (directPermissions != null && !directPermissions.isEmpty()) {
			java.util.List<String> perms = new java.util.ArrayList<>();
			for (Permission p : directPermissions) {
				perms.add(p.getCode());
			}
			map.put("directPermissions", perms);
		}
		return map;
	}

	public static User fromMap(java.util.Map<String, Object> map) {
		User user = new User();
		user.setUsername((String) map.get("username"));
		user.setPasswordHash((String) map.get("passwordHash"));
		user.setDisplayName((String) map.get("displayName"));
		if (map.containsKey("active")) {
			user.setActive((Boolean) map.get("active"));
		}
		return user;
	}

	@Override
	public String toString() {
		return displayName != null ? displayName : username;
	}
}
