package scheduler.controller;

import java.io.IOException;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import scheduler.app.App;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.IconUtils;

public class MainController {
	private static MainController instance;
	private static final double SIDEBAR_EXPANDED_WIDTH = 220.0;
	private static final double SIDEBAR_COMPACT_WIDTH = 72.0;
	private static final double SNAP_THRESHOLD = 146.0; // midpoint between compact and expanded

	@FXML
	private BorderPane mainLayout;

	@FXML
	private HBox sidebarContainer;

	@FXML
	private VBox sidebar;

	@FXML
	private VBox sidebarHeaderExpanded;

	@FXML
	private StackPane sidebarHeaderCompact;

	@FXML
	private VBox userInfoExpanded;

	@FXML
	private StackPane userInfoCompact;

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
	private Button logoutButtonCompact;

	@FXML
	private Label userDisplayLabel;

	@FXML
	private Label userRoleLabel;

	@FXML
	private Label versionLabel;

	@FXML
	private Region sidebarDragHandle;

	@FXML
	private Region userIconPlaceholder;

	@FXML
	private Region logoutIconPlaceholder;

	private List<Button> navButtons;
	private boolean sidebarExpanded = true;

	/**
	 * Gets the singleton instance of MainController.
	 */
	public static MainController getInstance() {
		return instance;
	}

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

		// Set logout icon for compact mode
		Node logoutIcon = IconUtils.getSidebarIconNode("logout");
		if (logoutIcon != null) {
			logoutButtonCompact.setGraphic(logoutIcon);
		}

		// Set logout icon for expanded mode
		Node logoutIconExpanded = IconUtils.getSidebarIconNode("logout");
		if (logoutIconExpanded != null) {
			logoutButton.setGraphic(logoutIconExpanded);
			logoutButton.setGraphicTextGap(10);
		}

		// Set user info
		SessionManager session = SessionManager.getInstance();
		String displayName = session.getCurrentUserDisplayName();
		userDisplayLabel.setText(displayName);
		userRoleLabel.setText(session.getCurrentUserRoleName());

		// Set user initial for compact mode
		if (displayName != null && !displayName.isEmpty()) {
			String initial = displayName.substring(0, 1).toUpperCase();
			Label initialLabel = new Label(initial);
			initialLabel.getStyleClass().add("user-initial-label");
			userInfoCompact.getChildren().clear();
			userInfoCompact.getChildren().add(initialLabel);
		}

		// Configure navigation visibility based on permissions
		configureNavPermissions();

		// Setup drag handle for sidebar collapse/expand
		setupSidebarDragHandle();

		// Setup tooltips for compact mode
		setupTooltips();

		showDashboard(null);
	}

	private void setupSidebarDragHandle() {
		sidebarDragHandle.setCursor(Cursor.H_RESIZE);

		sidebarDragHandle.setOnMousePressed(event -> {
			event.consume();
		});

		sidebarDragHandle.setOnMouseDragged(event -> {
			// Calculate the target width based on cursor position
			// The cursor X position relative to the scene represents where the sidebar edge should be
			double targetWidth = event.getSceneX();

			// Snap to nearest state based on threshold
			if (targetWidth < SNAP_THRESHOLD) {
				if (sidebarExpanded) {
					setSidebarCompact();
				}
			} else {
				if (!sidebarExpanded) {
					setSidebarExpanded();
				}
			}
			event.consume();
		});

		sidebarDragHandle.setOnMouseReleased(event -> {
			// Final snap based on cursor position
			double targetWidth = event.getSceneX();
			if (targetWidth < SNAP_THRESHOLD) {
				setSidebarCompact();
			} else {
				setSidebarExpanded();
			}
			event.consume();
		});
	}

	private void setupTooltips() {
		// Add tooltips for nav buttons (shown in compact mode)
		dashboardButton.setTooltip(new Tooltip("Dashboard"));
		schedulingButton.setTooltip(new Tooltip("Scheduling"));
		classroomsButton.setTooltip(new Tooltip("Classrooms"));
		coursesButton.setTooltip(new Tooltip("Courses"));
		sectionsButton.setTooltip(new Tooltip("Sections"));
		studentsButton.setTooltip(new Tooltip("Students"));
		usersButton.setTooltip(new Tooltip("Users"));
		rolesButton.setTooltip(new Tooltip("Roles"));

		// Tooltips for compact user info and logout
		if (userInfoCompact != null) {
			Tooltip userTooltip = new Tooltip(
				userDisplayLabel.getText() + " (" + userRoleLabel.getText() + ")"
			);
			Tooltip.install(userInfoCompact, userTooltip);
		}
		if (logoutButtonCompact != null) {
			logoutButtonCompact.setTooltip(new Tooltip("Sign Out"));
		}
	}

	private void setSidebarExpanded() {
		sidebarExpanded = true;
		sidebar.setPrefWidth(SIDEBAR_EXPANDED_WIDTH);
		sidebar.setMinWidth(SIDEBAR_EXPANDED_WIDTH);
		sidebar.setMaxWidth(SIDEBAR_EXPANDED_WIDTH);

		// Show expanded elements
		sidebarHeaderExpanded.setVisible(true);
		sidebarHeaderExpanded.setManaged(true);
		userInfoExpanded.setVisible(true);
		userInfoExpanded.setManaged(true);
		logoutButton.setVisible(true);
		logoutButton.setManaged(true);
		versionLabel.setVisible(true);
		versionLabel.setManaged(true);

		// Hide compact elements
		sidebarHeaderCompact.setVisible(false);
		sidebarHeaderCompact.setManaged(false);
		userInfoCompact.setVisible(false);
		userInfoCompact.setManaged(false);
		logoutButtonCompact.setVisible(false);
		logoutButtonCompact.setManaged(false);

		// Update nav buttons to show text
		for (Button btn : navButtons) {
			btn.setContentDisplay(ContentDisplay.LEFT);
			btn.getStyleClass().remove("nav-button-compact");
		}

		sidebar.getStyleClass().remove("sidebar-compact");
	}

	private void setSidebarCompact() {
		sidebarExpanded = false;
		sidebar.setPrefWidth(SIDEBAR_COMPACT_WIDTH);
		sidebar.setMinWidth(SIDEBAR_COMPACT_WIDTH);
		sidebar.setMaxWidth(SIDEBAR_COMPACT_WIDTH);

		// Hide expanded elements
		sidebarHeaderExpanded.setVisible(false);
		sidebarHeaderExpanded.setManaged(false);
		userInfoExpanded.setVisible(false);
		userInfoExpanded.setManaged(false);
		logoutButton.setVisible(false);
		logoutButton.setManaged(false);
		versionLabel.setVisible(false);
		versionLabel.setManaged(false);

		// Show compact elements
		sidebarHeaderCompact.setVisible(true);
		sidebarHeaderCompact.setManaged(true);
		userInfoCompact.setVisible(true);
		userInfoCompact.setManaged(true);
		logoutButtonCompact.setVisible(true);
		logoutButtonCompact.setManaged(true);

		// Update nav buttons to show only icons
		for (Button btn : navButtons) {
			btn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
			if (!btn.getStyleClass().contains("nav-button-compact")) {
				btn.getStyleClass().add("nav-button-compact");
			}
		}

		if (!sidebar.getStyleClass().contains("sidebar-compact")) {
			sidebar.getStyleClass().add("sidebar-compact");
		}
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
