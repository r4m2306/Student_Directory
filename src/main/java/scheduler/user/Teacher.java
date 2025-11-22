package scheduler.user;

import scheduler.Role;

/**
 * User with the TEACHER role.
 */
public class Teacher extends User {

	public Teacher(String username, String password) {
		super(username, password, Role.TEACHER);
	}
}
