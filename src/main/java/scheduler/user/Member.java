package scheduler.user;

import scheduler.Role;

/**
 * User with the USER role.
 */
public final class Member extends User {

	public Member(String username, String password) {
		super(username, password, Role.MEMBER);
	}
}
