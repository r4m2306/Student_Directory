package scheduler.service;

/**
 * Defines all permission codes used in the application.
 * These codes are used to check access to specific actions.
 */
public final class Permissions {

	private Permissions() {}

	// Dashboard permissions
	public static final String DASHBOARD_VIEW = "dashboard.view";

	// Classroom permissions
	public static final String CLASSROOM_VIEW = "classroom.view";
	public static final String CLASSROOM_ADD = "classroom.add";
	public static final String CLASSROOM_EDIT = "classroom.edit";
	public static final String CLASSROOM_DELETE = "classroom.delete";

	// Course permissions
	public static final String COURSE_VIEW = "course.view";
	public static final String COURSE_ADD = "course.add";
	public static final String COURSE_EDIT = "course.edit";
	public static final String COURSE_DELETE = "course.delete";

	// Section permissions
	public static final String SECTION_VIEW = "section.view";
	public static final String SECTION_ADD = "section.add";
	public static final String SECTION_EDIT = "section.edit";
	public static final String SECTION_DELETE = "section.delete";

	// Student permissions
	public static final String STUDENT_VIEW = "student.view";
	public static final String STUDENT_ADD = "student.add";
	public static final String STUDENT_EDIT = "student.edit";
	public static final String STUDENT_DELETE = "student.delete";

	// Schedule permissions
	public static final String SCHEDULE_VIEW = "schedule.view";
	public static final String SCHEDULE_ADD = "schedule.add";
	public static final String SCHEDULE_EDIT = "schedule.edit";
	public static final String SCHEDULE_DELETE = "schedule.delete";

	// User management permissions
	public static final String USER_VIEW = "user.view";
	public static final String USER_ADD = "user.add";
	public static final String USER_EDIT = "user.edit";
	public static final String USER_DELETE = "user.delete";

	// Role management permissions
	public static final String ROLE_VIEW = "role.view";
	public static final String ROLE_ADD = "role.add";
	public static final String ROLE_EDIT = "role.edit";
	public static final String ROLE_DELETE = "role.delete";

	// Special permissions
	public static final String IS_TEACHER = "is.teacher";
}
