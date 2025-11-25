package scheduler.service;

import scheduler.model.User;

/**
 * Manages the current user session.
 * This is a singleton that tracks the logged-in user.
 */
public class SessionManager {

	private static SessionManager instance;
	private User currentUser;
	private Integer selectedCourseId;
	private Integer selectedClassroomId;

	private SessionManager() {}

	public static synchronized SessionManager getInstance() {
		if (instance == null) {
			instance = new SessionManager();
		}
		return instance;
	}

	/**
	 * Sets the current logged-in user.
	 */
	public void setCurrentUser(User user) {
		this.currentUser = user;
	}

	/**
	 * Gets the current logged-in user.
	 */
	public User getCurrentUser() {
		return currentUser;
	}

	/**
	 * Checks if a user is currently logged in.
	 */
	public boolean isLoggedIn() {
		return currentUser != null;
	}

	/**
	 * Logs out the current user.
	 */
	public void logout() {
		this.currentUser = null;
	}

	/**
	 * Checks if the current user has a specific permission.
	 * 
	 * @param permissionCode the permission code to check
	 * @return true if the user has the permission
	 */
	public boolean hasPermission(String permissionCode) {
		if (currentUser == null) {
			return false;
		}
		return currentUser.hasPermission(permissionCode);
	}

	/**
	 * Gets the display name of the current user.
	 */
	public String getCurrentUserDisplayName() {
		if (currentUser == null) {
			return "Guest";
		}
		return currentUser.getDisplayName() != null 
			? currentUser.getDisplayName() 
			: currentUser.getUsername();
	}

	/**
	 * Gets the role name of the current user.
	 */
	public String getCurrentUserRoleName() {
		if (currentUser == null || currentUser.getRole() == null) {
			return "No Role";
		}
		return currentUser.getRole().getName();
	}

	/**
	 * Sets the selected course ID for navigation.
	 */
	public void setSelectedCourseId(Integer courseId) {
		this.selectedCourseId = courseId;
	}

	/**
	 * Gets and clears the selected course ID.
	 */
	public Integer consumeSelectedCourseId() {
		Integer id = this.selectedCourseId;
		this.selectedCourseId = null;
		return id;
	}

	/**
	 * Sets the selected classroom ID for navigation.
	 */
	public void setSelectedClassroomId(Integer classroomId) {
		this.selectedClassroomId = classroomId;
	}

	/**
	 * Gets and clears the selected classroom ID.
	 */
	public Integer consumeSelectedClassroomId() {
		Integer id = this.selectedClassroomId;
		this.selectedClassroomId = null;
		return id;
	}
}
