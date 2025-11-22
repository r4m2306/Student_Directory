package scheduler.user;

import scheduler.Role;

/**
 * User with the STUDENT role.
 */
public class Student extends User {

	public Student(String username, String password) {
		super(username, password, Role.STUDENT);
	}
}
