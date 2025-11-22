package scheduler;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Enumerates the roles recognized by the scheduler system and captures their permissions.
 */
public enum Role {
	ADMIN(EnumSet.allOf(Permission.class)),
	TEACHER(
		EnumSet.of(
			Permission.MANAGE_ROOMS,
			Permission.MANAGE_ALL_BOOKINGS,
			Permission.VIEW_SCHEDULES
		)
	),
	STUDENT(EnumSet.of(Permission.VIEW_SCHEDULES));

	private final EnumSet<Permission> permissions;

	Role(EnumSet<Permission> permissions) {
		this.permissions = EnumSet.copyOf(permissions);
	}

	public boolean canManageUsers() {
		return hasPermission(Permission.MANAGE_USERS);
	}

	public boolean canManageRooms() {
		return hasPermission(Permission.MANAGE_ROOMS);
	}

	public boolean canManageAllBookings() {
		return hasPermission(Permission.MANAGE_ALL_BOOKINGS);
	}

	public boolean canViewSchedules() {
		return hasPermission(Permission.VIEW_SCHEDULES);
	}

	public boolean hasPermission(Permission permission) {
		return permissions.contains(permission);
	}

	public Set<Permission> getPermissions() {
		return Collections.unmodifiableSet(permissions);
	}

	public static Role fromString(String value) {
		if (value == null) {
			throw new IllegalArgumentException("Role value cannot be null");
		}
		String normalized = value.trim().toUpperCase(Locale.ROOT);
		return switch (normalized) {
			case "ADMIN" -> ADMIN;
			case "TEACHER", "SCHEDULER", "MEMBER" -> TEACHER;
			case "STUDENT", "GUEST" -> STUDENT;
			default -> throw new IllegalArgumentException(
				"Unknown role: " + value
			);
		};
	}

	public enum Permission {
		MANAGE_USERS,
		MANAGE_ROOMS,
		MANAGE_ALL_BOOKINGS,
		VIEW_SCHEDULES,
	}
}
