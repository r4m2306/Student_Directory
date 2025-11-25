package scheduler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a role that groups permissions together.
 * Users can be assigned roles to inherit their permissions.
 */
public class Role {

	private int id;
	private String name;
	private String description;
	private List<Permission> permissions;

	public Role() {
		this.permissions = new ArrayList<>();
	}

	public Role(int id, String name, String description) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.permissions = new ArrayList<>();
	}

	public Role(String name, String description) {
		this(0, name, description);
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public List<Permission> getPermissions() {
		return permissions;
	}

	public void setPermissions(List<Permission> permissions) {
		this.permissions = permissions != null ? permissions : new ArrayList<>();
	}

	public void addPermission(Permission permission) {
		if (!permissions.contains(permission)) {
			permissions.add(permission);
		}
	}

	public void removePermission(Permission permission) {
		permissions.remove(permission);
	}

	public boolean hasPermission(String permissionCode) {
		return permissions.stream()
			.anyMatch(p -> p.getCode().equals(permissionCode));
	}

	public java.util.Map<String, Object> toMap() {
		java.util.Map<String, Object> map = new java.util.HashMap<>();
		map.put("name", name);
		map.put("description", description);
		if (permissions != null && !permissions.isEmpty()) {
			java.util.List<String> perms = new java.util.ArrayList<>();
			for (Permission p : permissions) {
				perms.add(p.getCode());
			}
			map.put("permissions", perms);
		}
		return map;
	}

	public static Role fromMap(java.util.Map<String, Object> map) {
		Role role = new Role();
		role.setName((String) map.get("name"));
		role.setDescription((String) map.get("description"));
		return role;
	}

	@Override
	public String toString() {
		return name;
	}
}
