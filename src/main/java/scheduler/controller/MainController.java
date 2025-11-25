package scheduler.controller;

import java.io.IOException;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import scheduler.app.App;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.IconUtils;

public class MainController {

	private static MainController instance;

	@FXML
	private BorderPane mainLayout;

	@FXML
	private Button dashboardButton;

	@FXML
	private Button schedulingButton;

	@FXML
	private Button classroomsButton;

	@FXML
	private Button coursesButton;

	@FXML
	private Button sectionsButton;

	@FXML
	private Button studentsButton;

	@FXML
	private Button usersButton;

	@FXML
	private Button rolesButton;

	@FXML
	private Button logoutButton;

	@FXML
	private Label userDisplayLabel;

	@FXML
	private Label userRoleLabel;

	private List<Button> navButtons;

	@FXML
	public void initialize() {
		instance = this;
		
		navButtons = List.of(
			dashboardButton,
			schedulingButton,
			classroomsButton,
			coursesButton,
			sectionsButton,
			studentsButton,
			usersButton,
			rolesButton
		);

		// Set icons
		IconUtils.setSidebarIcon(dashboardButton, "dashboard");
		IconUtils.setSidebarIcon(schedulingButton, "scheduling");
		IconUtils.setSidebarIcon(classroomsButton, "classrooms");
		IconUtils.setSidebarIcon(coursesButton, "courses");
		IconUtils.setSidebarIcon(sectionsButton, "section");
		IconUtils.setSidebarIcon(studentsButton, "student");
		IconUtils.setSidebarIcon(usersButton, "users");
		IconUtils.setSidebarIcon(rolesButton, "roles");

		// Set user info
		SessionManager session = SessionManager.getInstance();
		userDisplayLabel.setText(session.getCurrentUserDisplayName());
		userRoleLabel.setText(session.getCurrentUserRoleName());

		// Configure navigation visibility based on permissions
		configureNavPermissions();

		showDashboard(null);
	}

	/**
	 * Gets the singleton instance of MainController.
	 */
	public static MainController getInstance() {
		return instance;
	}

	private void configureNavPermissions() {
		SessionManager session = SessionManager.getInstance();

		// Dashboard
		dashboardButton.setVisible(
			session.hasPermission(Permissions.DASHBOARD_VIEW)
		);
		dashboardButton.setManaged(
			session.hasPermission(Permissions.DASHBOARD_VIEW)
		);

		// Scheduling
		schedulingButton.setVisible(
			session.hasPermission(Permissions.SCHEDULE_VIEW)
		);
		schedulingButton.setManaged(
			session.hasPermission(Permissions.SCHEDULE_VIEW)
		);

		// Classrooms
		classroomsButton.setVisible(
			session.hasPermission(Permissions.CLASSROOM_VIEW)
		);
		classroomsButton.setManaged(
			session.hasPermission(Permissions.CLASSROOM_VIEW)
		);

		// Courses
		coursesButton.setVisible(
			session.hasPermission(Permissions.COURSE_VIEW)
		);
		coursesButton.setManaged(
			session.hasPermission(Permissions.COURSE_VIEW)
		);

		// Sections
		sectionsButton.setVisible(
			session.hasPermission(Permissions.SECTION_VIEW)
		);
		sectionsButton.setManaged(
			session.hasPermission(Permissions.SECTION_VIEW)
		);

		// Students
		studentsButton.setVisible(
			session.hasPermission(Permissions.STUDENT_VIEW)
		);
		studentsButton.setManaged(
			session.hasPermission(Permissions.STUDENT_VIEW)
		);

		// Users and Roles buttons require specific permissions
		usersButton.setVisible(session.hasPermission(Permissions.USER_VIEW));
		usersButton.setManaged(session.hasPermission(Permissions.USER_VIEW));

		rolesButton.setVisible(session.hasPermission(Permissions.ROLE_VIEW));
		rolesButton.setManaged(session.hasPermission(Permissions.ROLE_VIEW));
	}

	@FXML
	void showDashboard(ActionEvent event) {
		setActiveNav(dashboardButton);
		loadView("DashboardView");
	}

	@FXML
	void showClassrooms(ActionEvent event) {
		setActiveNav(classroomsButton);
		loadView("ClassroomView");
	}

	/**
	 * Navigate to the Classrooms view and select a specific classroom.
	 */
	public void navigateToClassroom(int classroomId) {
		SessionManager.getInstance().setSelectedClassroomId(classroomId);
		showClassrooms(null);
	}

	@FXML
	void showCourses(ActionEvent event) {
		setActiveNav(coursesButton);
		loadView("CourseView");
	}

	/**
	 * Navigate to the Courses view and select a specific course.
	 */
	public void navigateToCourse(int courseId) {
		SessionManager.getInstance().setSelectedCourseId(courseId);
		showCourses(null);
	}

	@FXML
	void showSections(ActionEvent event) {
		setActiveNav(sectionsButton);
		loadView("SectionView");
	}

	@FXML
	void showStudents(ActionEvent event) {
		setActiveNav(studentsButton);
		loadView("StudentView");
	}

	@FXML
	void showScheduler(ActionEvent event) {
		setActiveNav(schedulingButton);
		loadView("SchedulerView");
	}

	@FXML
	void showUsers(ActionEvent event) {
		setActiveNav(usersButton);
		loadView("UserView");
	}

	@FXML
	void showRoles(ActionEvent event) {
		setActiveNav(rolesButton);
		loadView("RoleView");
	}

	@FXML
	void handleLogout(ActionEvent event) {
		SessionManager.getInstance().logout();
		try {
			App.setRoot("LoginView");
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	private void loadView(String fxml) {
		try {
			FXMLLoader loader = new FXMLLoader(
				getClass().getResource("/view/" + fxml + ".fxml")
			);
			Parent view = loader.load();
			mainLayout.setCenter(view);
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	private void setActiveNav(Button activeButton) {
		if (navButtons == null) {
			return;
		}
		navButtons.forEach(btn ->
			btn.getStyleClass().remove("nav-button-active")
		);
		if (
			activeButton != null &&
			!activeButton.getStyleClass().contains("nav-button-active")
		) {
			activeButton.getStyleClass().add("nav-button-active");
		}
	}
}
