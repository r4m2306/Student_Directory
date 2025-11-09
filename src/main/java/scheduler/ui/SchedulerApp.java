package scheduler.ui;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javafx.animation.RotateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.Scene;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Separator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import scheduler.Role;
import scheduler.model.AttendanceSnapshot;
import scheduler.model.AuditLogEntry;
import scheduler.model.Booking;
import scheduler.model.Booking.AttendanceStatus;
import scheduler.model.ConflictResolutionSuggestion;
import scheduler.model.Room;
import scheduler.model.RoomUsageSnapshot;
import scheduler.model.TimeSlot;
import scheduler.notification.NotificationMessage;
import scheduler.persistence.FileManager;
import scheduler.service.BulkCancellationResult;
import scheduler.service.DashboardMetrics;
import scheduler.service.SchedulerSystem;
import scheduler.service.bulk.BulkImportResult;
import scheduler.user.User;
import scheduler.util.Logger;

/**
 * JavaFX front-end for the scheduler system.
 */
public final class SchedulerApp extends Application {

	private static final Logger LOG = Logger.forClass(SchedulerApp.class);

	private static final DateTimeFormatter DATE_TIME_FORMAT =
		DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	private static final DateTimeFormatter TIME_FORMAT =
		DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
		DateTimeFormatter.ofPattern("EEE, MMM d yyyy");

	private SchedulerSystem schedulerSystem;
	private Stage primaryStage;
	private User currentUser;

	private TableView<Room> roomTable;
	private TableView<Booking> bookingTable;
	private TableView<User> userTable;
	private TableView<AuditLogEntry> bookingAuditTable;
	private TableView<AuditLogEntry> userAuditTable;
	private ListView<NotificationMessage> notificationList;
	private TableView<AttendanceSnapshot> attendeeTable;
	private TableView<RoomUsageSnapshot> usageTable;
	private TableView<RoomUsageSnapshot.BookingSlice> usageDetailTable;
	private ListView<String> usageAlertList;

	private final ObservableList<Room> roomItems =
		FXCollections.observableArrayList();
	private final ObservableList<Booking> bookingItems =
		FXCollections.observableArrayList();
	private final ObservableList<User> userItems =
		FXCollections.observableArrayList();
	private final ObservableList<AuditLogEntry> bookingAuditItems =
		FXCollections.observableArrayList();
	private final ObservableList<AuditLogEntry> userAuditItems =
		FXCollections.observableArrayList();
	private final ObservableList<NotificationMessage> notificationItems =
		FXCollections.observableArrayList();
	private final ObservableList<AttendanceSnapshot> attendeeItems =
		FXCollections.observableArrayList();
	private final ObservableList<RoomUsageSnapshot> usageItems =
		FXCollections.observableArrayList();
	private final ObservableList<
		RoomUsageSnapshot.BookingSlice
	> usageDetailItems = FXCollections.observableArrayList();
	private final ObservableList<String> usageAlertItems =
		FXCollections.observableArrayList();
	private final ObservableList<Booking> dashboardUpcomingItems =
		FXCollections.observableArrayList();
	private final ObservableList<
		DashboardMetrics.PendingApproval
	> dashboardPendingItems = FXCollections.observableArrayList();

	private Label statusLabel;
	private Label bookingAuditPlaceholder;
	private Label userAuditPlaceholder;
	private Label notificationPlaceholder;
	private Label attendeePlaceholder;
	private Label usageSummaryLabel;
	private Label usageDetailPlaceholder;
	private Label usageAlertPlaceholder;
	private Button bulkCancelButton;
	private Button inviteAttendeesButton;
	private Button remindAttendeesButton;
	private Button acceptInviteButton;
	private Button declineInviteButton;
	private boolean currentUserIsAttendee;
	private AttendanceStatus currentUserAttendanceStatus;
	private LocalDate usageStartDateValue;
	private LocalDate usageEndDateValue;
	private LocalTime usageStartTimeValue;
	private LocalTime usageEndTimeValue;
	private Label dashboardRangeLabel;
	private Label dashboardUpcomingCountLabel;
	private Label dashboardPendingCountLabel;
	private Label dashboardUtilizationLabel;
	private Label dashboardUserCountLabel;
	private Label dashboardRoomCountLabel;
	private Label dashboardTodayBookingsLabel;
	private Label dashboardTodayCreatedLabel;
	private Label dashboardCapacityLabel;
	private Label dashboardUtilizationDetailLabel;
	private ListView<Booking> dashboardUpcomingList;
	private ListView<DashboardMetrics.PendingApproval> dashboardPendingList;
	private Label dashboardUpcomingPlaceholder;
	private Label dashboardPendingPlaceholder;
	private PieChart utilizationPieChart;
	private PieChart.Data dashboardBookedSlice;
	private PieChart.Data dashboardIdleSlice;

	@Override
	public void start(Stage stage) {
		schedulerSystem = new SchedulerSystem(new FileManager());
		primaryStage = stage;
		primaryStage.setTitle("Scheduler System");

		// Set window icon to calendar
		try {
			Image windowIcon = new Image(
				getClass().getResourceAsStream("/images/icons/calendar.png")
			);
			primaryStage.getIcons().add(windowIcon);
		} catch (Exception e) {
			LOG.warn("Could not load window icon: %s", e.getMessage());
		}

		showLoginScene();
		primaryStage.show();
	}

	private void showLoginScene() {
		// Main container with gradient background and image overlay
		BorderPane root = new BorderPane();

		// Use the correct approach for JavaFX CSS background images
		root.setStyle(
			"-fx-background-color: linear-gradient(to bottom, #f2f3f4, #f2f3f4);" +
			"-fx-background-image: url('/images/background.png');" +
			"-fx-background-size: cover;" +
			"-fx-background-position: center;" +
			"-fx-background-repeat: no-repeat;"
		);

		LOG.debug(
			"Applied background style with image: %s",
			"/images/background.png"
		);

		// Option 2: If you want to use the image as a full background cover instead:
		// root.setStyle("-fx-background-image: url('/images/background.jpg');" +
		//               "-fx-background-size: cover;" +
		//               "-fx-background-position: center;");

		// Left side - Inspiration and tips panel
		VBox leftPanel = createLeftPanel();

		// Right side - Login form panel
		VBox rightPanel = createLoginPanel();

		root.setLeft(leftPanel);
		root.setRight(rightPanel);

		// Header with app title
		HBox header = createHeader();
		root.setTop(header);

		Scene scene = new Scene(root, 1400, 800);
		primaryStage.setScene(scene);
		primaryStage.setMinWidth(1400);
		primaryStage.setMinHeight(800);
	}

	private HBox createHeader() {
		HBox header = new HBox(10);
		header.setPadding(new Insets(20));
		header.setStyle("-fx-background-color: rgba(255, 255, 255, 0.9);");

		// App calendar icon
		ImageView icon = new ImageView();
		try {
			icon.setImage(
				new Image(
					getClass().getResourceAsStream("/images/icons/calendar.png")
				)
			);
			icon.setFitWidth(24);
			icon.setFitHeight(24);
			icon.setPreserveRatio(true);

			RotateTransition swingAnimation = new RotateTransition(
				Duration.seconds(2),
				icon
			);
			swingAnimation.setFromAngle(-15); // Swing left 15 degrees
			swingAnimation.setToAngle(15); // Swing right 15 degrees
			swingAnimation.setAutoReverse(true); // Swing back
			swingAnimation.setCycleCount(RotateTransition.INDEFINITE); // Loop forever
			swingAnimation.play(); // Start the animation
		} catch (Exception e) {
			LOG.warn("Could not load calendar icon: %s", e.getMessage());
			// Fallback to text if image fails to load
			Label fallback = new Label("📅");
			fallback.setStyle("-fx-font-size: 24px;");
			header.getChildren().add(fallback);
		}

		// App title
		Label title = new Label("Scheduler System");
		title.setStyle(
			"-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #1976d2;"
		);

		// Student Edition subtitle
		Label subtitle = new Label("Student Edition");
		subtitle.setStyle("-fx-font-size: 14px; -fx-text-fill: #666;");

		header.getChildren().addAll(icon, title, subtitle);
		return header;
	}

	private VBox createLeftPanel() {
		VBox leftPanel = new VBox(30);
		leftPanel.setPadding(new Insets(50, 40, 50, 50));
		leftPanel.setPrefWidth(500);

		// Add decorative background elements from image file
		// leftPanel.setStyle("-fx-background-image: url('/images/notes-bg.png');" +
		//                    "-fx-background-repeat: repeat;" +
		//                    "-fx-background-size: auto;");

		// Temporary: Use a simple background color until you add notes-bg.png
		leftPanel.setStyle("-fx-background-color: rgba(255, 255, 255, 0.1);");

		// Daily Inspiration section
		VBox inspirationBox = new VBox(15);
		inspirationBox.setStyle(
			"-fx-background-color: rgba(255, 255, 255, 0.95); " +
			"-fx-background-radius: 15; -fx-padding: 25;" +
			"-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 8, 0, 0, 2);" +
			"-fx-border-color: rgba(25, 118, 210, 0.1);" +
			"-fx-border-width: 1; -fx-border-radius: 15;"
		);

		HBox inspirationHeader = new HBox(10);
		ImageView inspirationIcon = new ImageView();
		try {
			inspirationIcon.setImage(
				new Image(
					getClass()
						.getResourceAsStream("/images/icons/lightbulb.png")
				)
			);
			inspirationIcon.setFitWidth(20);
			inspirationIcon.setFitHeight(20);
			inspirationIcon.setPreserveRatio(true);
		} catch (Exception e) {
			LOG.warn("Could not load lightbulb icon: %s", e.getMessage());
		}
		Label inspirationTitle = new Label("Daily Inspiration");
		inspirationTitle.setStyle(
			"-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #1976d2;"
		);
		inspirationHeader
			.getChildren()
			.addAll(inspirationIcon, inspirationTitle);

		Label quote = new Label(
			"\"Success is the sum of small efforts repeated day in and day out.\""
		);
		quote.setStyle(
			"-fx-font-size: 14px; -fx-text-fill: #333; -fx-wrap-text: true;"
		);
		quote.setWrapText(true);

		Label author = new Label("— Robert Collier");
		author.setStyle(
			"-fx-font-size: 12px; -fx-text-fill: #666; -fx-font-style: italic;"
		);

		inspirationBox.getChildren().addAll(inspirationHeader, quote, author);

		// Study Smart section
		VBox studyBox = new VBox(15);
		studyBox.setStyle(
			"-fx-background-color: rgba(100, 181, 246, 0.25); " +
			"-fx-background-radius: 15; -fx-padding: 25;" +
			"-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 8, 0, 0, 2);" +
			"-fx-border-color: rgba(100, 181, 246, 0.3);" +
			"-fx-border-width: 1; -fx-border-radius: 15;"
		);

		HBox studyHeader = new HBox(10);
		ImageView studyIcon = new ImageView();
		try {
			studyIcon.setImage(
				new Image(
					getClass()
						.getResourceAsStream("/images/icons/brainstorm.png")
				)
			);
			studyIcon.setFitWidth(20);
			studyIcon.setFitHeight(20);
			studyIcon.setPreserveRatio(true);
		} catch (Exception e) {
			LOG.warn("Could not load brainstorm icon: %s", e.getMessage());
		}
		Label studyTitle = new Label("Study Smart");
		studyTitle.setStyle(
			"-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #1976d2;"
		);
		studyHeader.getChildren().addAll(studyIcon, studyTitle);

		VBox tipsList = new VBox(8);
		String[] tips = {
			"• Plan your week every Sunday",
			"• Take breaks every 25 minutes",
			"• Review notes within 24 hours",
		};

		for (String tip : tips) {
			Label tipLabel = new Label(tip);
			tipLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #444;");
			tipsList.getChildren().add(tipLabel);
		}

		studyBox.getChildren().addAll(studyHeader, tipsList);

		leftPanel.getChildren().addAll(inspirationBox, studyBox);
		return leftPanel;
	}

	private VBox createLoginPanel() {
		VBox rightPanel = new VBox();
		rightPanel.setPadding(new Insets(30));
		rightPanel.setPrefWidth(600);
		rightPanel.setMinWidth(500);
		rightPanel.setMaxWidth(700);
		rightPanel.setAlignment(javafx.geometry.Pos.CENTER);

		StackPane formContainer = new StackPane();
		final VBox[] loginHolder = new VBox[1];
		final VBox[] registerHolder = new VBox[1];
		Runnable showLogin = () -> swapForms(loginHolder[0], registerHolder[0]);
		Runnable showRegister = () ->
			swapForms(registerHolder[0], loginHolder[0]);
		loginHolder[0] = buildLoginForm(showRegister);
		registerHolder[0] = buildRegisterForm(showLogin);
		formContainer.getChildren().addAll(registerHolder[0], loginHolder[0]);
		swapForms(loginHolder[0], registerHolder[0]);
		rightPanel.getChildren().add(formContainer);
		return rightPanel;
	}

	private VBox buildLoginForm(Runnable showRegister) {
		VBox loginForm = new VBox(30);
		loginForm.setStyle(
			"-fx-background-color: white; -fx-background-radius: 20; " +
			"-fx-padding: 50; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 10, 0, 0, 5);"
		);
		loginForm.setMaxWidth(500);
		loginForm.setMinWidth(400);
		loginForm.setPrefWidth(450);
		loginForm.setAlignment(javafx.geometry.Pos.CENTER);

		VBox headerSection = createAuthHeader(
			"Sign in",
			"Welcome to your creative study space"
		);

		VBox inputSection = new VBox(20);

		String baseFieldStyle =
			"-fx-font-size: 16px; -fx-padding: 15; -fx-border-color: #ddd; " +
			"-fx-border-radius: 8; -fx-background-radius: 8;";

		VBox usernameGroup = new VBox(8);
		Label usernameLabel = new Label("Username or Email");
		usernameLabel.setStyle(
			"-fx-font-size: 13px; -fx-text-fill: #555; -fx-font-weight: bold;"
		);
		TextField usernameField = new TextField();
		usernameField.setPromptText("Enter your username or email");
		usernameField.setStyle(baseFieldStyle);
		usernameField.setPrefHeight(55);
		usernameField.setMaxWidth(Double.MAX_VALUE);
		usernameGroup.getChildren().addAll(usernameLabel, usernameField);

		VBox passwordGroup = new VBox(8);
		Label passwordLabel = new Label("Password");
		passwordLabel.setStyle(
			"-fx-font-size: 13px; -fx-text-fill: #555; -fx-font-weight: bold;"
		);
		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText("Enter your password");
		passwordField.setStyle(baseFieldStyle);
		passwordField.setPrefHeight(55);
		passwordField.setMaxWidth(Double.MAX_VALUE);
		passwordGroup.getChildren().addAll(passwordLabel, passwordField);

		inputSection.getChildren().addAll(usernameGroup, passwordGroup);

		Button loginButton = new Button("Login to Your Study Hub");
		loginButton.setDefaultButton(true);
		loginButton.setStyle(
			"-fx-background-color: #4285f4; -fx-text-fill: white; " +
			"-fx-font-size: 18px; -fx-font-weight: bold; -fx-padding: 18; " +
			"-fx-background-radius: 8; -fx-cursor: hand;"
		);
		loginButton.setMaxWidth(Double.MAX_VALUE);
		loginButton.setPrefHeight(60);

		Button registerButton = new Button("Create a New Account");
		registerButton.setStyle(
			"-fx-background-color: transparent; -fx-border-color: #4285f4; " +
			"-fx-text-fill: #4285f4; -fx-font-size: 16px; -fx-font-weight: bold; " +
			"-fx-padding: 15; -fx-border-radius: 8; -fx-background-radius: 8; -fx-cursor: hand;"
		);
		registerButton.setMaxWidth(Double.MAX_VALUE);
		registerButton.setPrefHeight(54);

		Label feedback = new Label();
		feedback.setStyle("-fx-text-fill: #d32f2f; -fx-font-size: 12px;");

		Label bottomText = new Label(
			"Ready to organize your academic journey?"
		);
		bottomText.setStyle("-fx-font-size: 12px; -fx-text-fill: #888;");
		bottomText.setAlignment(javafx.geometry.Pos.CENTER);

		loginButton.setOnAction(event -> {
			String username = usernameField.getText().trim();
			String password = passwordField.getText();
			Optional<User> authenticated = schedulerSystem.authenticate(
				username,
				password
			);
			if (authenticated.isPresent()) {
				currentUser = authenticated.get();
				showDashboard();
				setStatus("Logged in as " + currentUser.getUsername());
			} else {
				feedback.setText("Invalid credentials. Please try again.");
				usernameField.setStyle(
					baseFieldStyle + "; -fx-border-color: #d32f2f;"
				);
				passwordField.setStyle(
					baseFieldStyle + "; -fx-border-color: #d32f2f;"
				);
			}
		});

		registerButton.setOnAction(event -> {
			feedback.setText("");
			usernameField.setStyle(baseFieldStyle);
			passwordField.setStyle(baseFieldStyle);
			usernameField.clear();
			passwordField.clear();
			showRegister.run();
		});

		usernameField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					usernameField.setStyle(
						"-fx-font-size: 16px; -fx-padding: 15; -fx-border-color: #4285f4; " +
						"-fx-border-radius: 8; -fx-background-radius: 8;"
					);
					feedback.setText("");
				}
			});

		passwordField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					passwordField.setStyle(
						"-fx-font-size: 16px; -fx-padding: 15; -fx-border-color: #4285f4; " +
						"-fx-border-radius: 8; -fx-background-radius: 8;"
					);
					feedback.setText("");
				}
			});

		loginForm
			.getChildren()
			.addAll(
				headerSection,
				inputSection,
				loginButton,
				registerButton,
				feedback,
				bottomText
			);
		StackPane.setAlignment(loginForm, javafx.geometry.Pos.CENTER);
		return loginForm;
	}

	private VBox buildRegisterForm(Runnable showLogin) {
		VBox registerForm = new VBox(30);
		registerForm.setStyle(
			"-fx-background-color: white; -fx-background-radius: 20; " +
			"-fx-padding: 50; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 10, 0, 0, 5);"
		);
		registerForm.setMaxWidth(500);
		registerForm.setMinWidth(400);
		registerForm.setPrefWidth(450);
		registerForm.setAlignment(javafx.geometry.Pos.CENTER);

		VBox headerSection = createAuthHeader(
			"Create account",
			"Join the scheduler community"
		);

		String baseFieldStyle =
			"-fx-font-size: 16px; -fx-padding: 15; -fx-border-color: #ddd; " +
			"-fx-border-radius: 8; -fx-background-radius: 8;";

		VBox inputSection = new VBox(20);

		VBox usernameGroup = new VBox(8);
		Label usernameLabel = new Label("Username");
		usernameLabel.setStyle(
			"-fx-font-size: 13px; -fx-text-fill: #555; -fx-font-weight: bold;"
		);
		TextField usernameField = new TextField();
		usernameField.setPromptText("Choose a username");
		usernameField.setStyle(baseFieldStyle);
		usernameField.setPrefHeight(55);
		usernameField.setMaxWidth(Double.MAX_VALUE);
		usernameGroup.getChildren().addAll(usernameLabel, usernameField);

		VBox passwordGroup = new VBox(8);
		Label passwordLabel = new Label("Password");
		passwordLabel.setStyle(
			"-fx-font-size: 13px; -fx-text-fill: #555; -fx-font-weight: bold;"
		);
		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText("Create a password");
		passwordField.setStyle(baseFieldStyle);
		passwordField.setPrefHeight(55);
		passwordField.setMaxWidth(Double.MAX_VALUE);
		passwordGroup.getChildren().addAll(passwordLabel, passwordField);

		VBox confirmGroup = new VBox(8);
		Label confirmLabel = new Label("Confirm Password");
		confirmLabel.setStyle(
			"-fx-font-size: 13px; -fx-text-fill: #555; -fx-font-weight: bold;"
		);
		PasswordField confirmField = new PasswordField();
		confirmField.setPromptText("Re-enter your password");
		confirmField.setStyle(baseFieldStyle);
		confirmField.setPrefHeight(55);
		confirmField.setMaxWidth(Double.MAX_VALUE);
		confirmGroup.getChildren().addAll(confirmLabel, confirmField);

		inputSection
			.getChildren()
			.addAll(usernameGroup, passwordGroup, confirmGroup);

		Button createAccountButton = new Button("Create Account");
		createAccountButton.setDefaultButton(true);
		createAccountButton.setStyle(
			"-fx-background-color: #4285f4; -fx-text-fill: white; " +
			"-fx-font-size: 18px; -fx-font-weight: bold; -fx-padding: 18; " +
			"-fx-background-radius: 8; -fx-cursor: hand;"
		);
		createAccountButton.setMaxWidth(Double.MAX_VALUE);
		createAccountButton.setPrefHeight(60);

		Button backToLoginButton = new Button("Back to Sign In");
		backToLoginButton.setStyle(
			"-fx-background-color: transparent; -fx-border-color: #4285f4; " +
			"-fx-text-fill: #4285f4; -fx-font-size: 16px; -fx-font-weight: bold; " +
			"-fx-padding: 15; -fx-border-radius: 8; -fx-background-radius: 8; -fx-cursor: hand;"
		);
		backToLoginButton.setMaxWidth(Double.MAX_VALUE);
		backToLoginButton.setPrefHeight(54);

		Label feedback = new Label();
		feedback.setStyle("-fx-text-fill: #d32f2f; -fx-font-size: 12px;");

		Label bottomText = new Label(
			"Already have an account? Sign in to continue."
		);
		bottomText.setStyle("-fx-font-size: 12px; -fx-text-fill: #888;");
		bottomText.setAlignment(javafx.geometry.Pos.CENTER);

		createAccountButton.setOnAction(event -> {
			try {
				String username = usernameField.getText().trim();
				String password = passwordField.getText();
				String confirm = confirmField.getText();
				if (username.isEmpty()) {
					throw new IllegalArgumentException("Username is required");
				}
				if (password.isEmpty()) {
					throw new IllegalArgumentException("Password is required");
				}
				if (!password.equals(confirm)) {
					throw new IllegalArgumentException(
						"Passwords do not match"
					);
				}
				currentUser = schedulerSystem.registerGuest(username, password);
				setStatus(
					"Account created. Logged in as " + currentUser.getUsername()
				);
				showDashboard();
			} catch (RuntimeException ex) {
				feedback.setText(ex.getMessage());
				usernameField.setStyle(
					baseFieldStyle + "; -fx-border-color: #d32f2f;"
				);
				passwordField.setStyle(
					baseFieldStyle + "; -fx-border-color: #d32f2f;"
				);
				confirmField.setStyle(
					baseFieldStyle + "; -fx-border-color: #d32f2f;"
				);
			}
		});

		backToLoginButton.setOnAction(event -> {
			feedback.setText("");
			usernameField.setStyle(baseFieldStyle);
			passwordField.setStyle(baseFieldStyle);
			confirmField.setStyle(baseFieldStyle);
			usernameField.clear();
			passwordField.clear();
			confirmField.clear();
			showLogin.run();
		});

		usernameField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					usernameField.setStyle(
						"-fx-font-size: 16px; -fx-padding: 15; -fx-border-color: #4285f4; " +
						"-fx-border-radius: 8; -fx-background-radius: 8;"
					);
					feedback.setText("");
				}
			});

		passwordField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					passwordField.setStyle(
						"-fx-font-size: 16px; -fx-padding: 15; -fx-border-color: #4285f4; " +
						"-fx-border-radius: 8; -fx-background-radius: 8;"
					);
					feedback.setText("");
				}
			});

		confirmField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					confirmField.setStyle(
						"-fx-font-size: 16px; -fx-padding: 15; -fx-border-color: #4285f4; " +
						"-fx-border-radius: 8; -fx-background-radius: 8;"
					);
					feedback.setText("");
				}
			});

		registerForm
			.getChildren()
			.addAll(
				headerSection,
				inputSection,
				createAccountButton,
				backToLoginButton,
				feedback,
				bottomText
			);
		StackPane.setAlignment(registerForm, javafx.geometry.Pos.CENTER);
		return registerForm;
	}

	private VBox createAuthHeader(String title, String subtitle) {
		VBox headerSection = new VBox(15);
		headerSection.setAlignment(javafx.geometry.Pos.CENTER);

		VBox userIconContainer = new VBox();
		userIconContainer.setStyle(
			"-fx-background-color: #4285f4; " +
			"-fx-background-radius: 50px; " +
			"-fx-min-width: 80px; -fx-min-height: 80px; " +
			"-fx-max-width: 80px; -fx-max-height: 80px; " +
			"-fx-alignment: center;"
		);
		userIconContainer.setAlignment(javafx.geometry.Pos.CENTER);

		ImageView userIcon = new ImageView();
		try {
			userIcon.setImage(
				new Image(
					getClass().getResourceAsStream("/images/icons/profile.png")
				)
			);
			userIcon.setFitWidth(40);
			userIcon.setFitHeight(40);
			userIcon.setPreserveRatio(true);
			userIconContainer.getChildren().add(userIcon);
		} catch (Exception e) {
			LOG.warn("Could not load profile icon: %s", e.getMessage());
			Label fallback = new Label("👤");
			fallback.setStyle("-fx-font-size: 36px; -fx-text-fill: white;");
			userIconContainer.getChildren().add(fallback);
		}

		Label titleLabel = new Label(title);
		titleLabel.setStyle(
			"-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #333;"
		);

		Label subtitleLabel = new Label(subtitle);
		subtitleLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #666;");

		headerSection
			.getChildren()
			.addAll(userIconContainer, titleLabel, subtitleLabel);
		return headerSection;
	}

	private void swapForms(VBox toShow, VBox toHide) {
		if (toShow != null) {
			toShow.setVisible(true);
			toShow.setManaged(true);
		}
		if (toHide != null) {
			toHide.setVisible(false);
			toHide.setManaged(false);
		}
	}

	private void showDashboard() {
		BorderPane root = new BorderPane();
		root.setPadding(new Insets(12));
		root.setStyle("-fx-background-color: #f5f5f5;");

		root.setTop(buildHeader());

		TabPane tabPane = new TabPane();
		tabPane.setStyle("-fx-background-color: transparent;");
		tabPane.getTabs().add(buildDashboardTab());
		tabPane.getTabs().add(buildRoomsTab());
		tabPane.getTabs().add(buildBookingsTab());
		tabPane.getTabs().add(buildUsageTab());
		Tab usersTab = buildUsersTab();
		if (usersTab != null) {
			tabPane.getTabs().add(usersTab);
		}
		tabPane.getTabs().add(buildNotificationsTab());
		root.setCenter(tabPane);

		statusLabel = new Label("Ready");
		statusLabel.setPadding(new Insets(6, 0, 0, 4));
		root.setBottom(statusLabel);

		refreshRooms();
		refreshBookings();
		refreshUsers();
		refreshNotifications();

		Scene scene = new Scene(root, 960, 600);
		primaryStage.setScene(scene);
	}

	private HBox buildHeader() {
		HBox header = new HBox(12);
		header.setPadding(new Insets(0, 0, 12, 0));

		Label userLabel = new Label(
			"Logged in as " +
			currentUser.getUsername() +
			" (" +
			currentUser.getRole() +
			")"
		);

		Button logout = new Button("Logout");
		logout.setOnAction(event -> {
			currentUser = null;
			showLoginScene();
		});

		Button exit = new Button("Exit");
		exit.setOnAction(event -> Platform.exit());

		header.getChildren().addAll(userLabel, logout, exit);
		return header;
	}

	private Tab buildDashboardTab() {
		VBox root = new VBox(24);
		root.setPadding(new Insets(18, 18, 24, 18));
		root.setStyle("-fx-background-color: transparent;");

		dashboardRangeLabel = new Label("Overview");
		dashboardRangeLabel.setStyle(
			"-fx-text-fill: #111111; -fx-font-size: 14px; -fx-font-weight: bold;"
		);
		root.getChildren().add(dashboardRangeLabel);

		dashboardUpcomingCountLabel = createMetricValueLabel();
		dashboardPendingCountLabel = createMetricValueLabel();
		dashboardUtilizationLabel = createMetricValueLabel();
		dashboardUserCountLabel = createMetricValueLabel();
		dashboardRoomCountLabel = createMetricValueLabel();
		dashboardTodayBookingsLabel = createMetricValueLabel();
		dashboardTodayCreatedLabel = createMetricValueLabel();
		dashboardCapacityLabel = createMetricValueLabel();

		FlowPane statRow = new FlowPane();
		statRow.setHgap(16);
		statRow.setVgap(16);
		statRow.setPrefWrapLength(960);
		statRow.setRowValignment(VPos.TOP);
		statRow
			.getChildren()
			.addAll(
				createStatCard(
					"Upcoming bookings",
					dashboardUpcomingCountLabel,
					"Next 7 days"
				),
				createStatCard(
					"Pending approvals",
					dashboardPendingCountLabel,
					"Invites awaiting action"
				),
				createStatCard(
					"Utilization",
					dashboardUtilizationLabel,
					"Average (7-day window)"
				)
			);
		switch (currentUser.getRole()) {
			case ADMIN -> {
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Total users",
							dashboardUserCountLabel,
							"Active accounts"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Total rooms",
							dashboardRoomCountLabel,
							"Rooms managed"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Schedules today",
							dashboardTodayBookingsLabel,
							"Bookings happening today"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Capacity in use",
							dashboardCapacityLabel,
							"Current vs total capacity"
						)
					);
			}
			case SCHEDULER -> {
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Total rooms",
							dashboardRoomCountLabel,
							"Rooms managed"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Schedules today",
							dashboardTodayBookingsLabel,
							"Bookings happening today"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Schedules created today",
							dashboardTodayCreatedLabel,
							"New bookings logged"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Capacity in use",
							dashboardCapacityLabel,
							"Current vs total capacity"
						)
					);
			}
			case MEMBER, GUEST -> {
				// Members and guests keep the base cards only.
			}
		}
		root.getChildren().add(statRow);

		HBox contentRow = new HBox(16);
		contentRow.setAlignment(javafx.geometry.Pos.TOP_LEFT);

		VBox upcomingCard = createContentCard("Upcoming schedule");
		dashboardUpcomingPlaceholder = createDashboardPlaceholder(
			"No upcoming bookings in the next 7 days."
		);
		dashboardUpcomingList = new ListView<>(dashboardUpcomingItems);
		dashboardUpcomingList.setPlaceholder(dashboardUpcomingPlaceholder);
		configureDashboardListView(dashboardUpcomingList);
		dashboardUpcomingList.setCellFactory(list ->
			new ListCell<>() {
				@Override
				protected void updateItem(Booking item, boolean empty) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						return;
					}
					StringBuilder builder = new StringBuilder();
					builder.append(bookingDisplayName(item));
					builder.append(System.lineSeparator());
					builder
						.append(item.getRoom().getName())
						.append(" - Owner: ")
						.append(item.getBookedBy());
					setText(builder.toString());
					setGraphic(null);
					setStyle(
						"-fx-text-fill: #111111; -fx-padding: 6 0 6 0; -fx-background-color: transparent;"
					);
				}
			}
		);
		VBox.setVgrow(dashboardUpcomingList, Priority.ALWAYS);
		upcomingCard.getChildren().add(dashboardUpcomingList);
		HBox.setHgrow(upcomingCard, Priority.ALWAYS);

		VBox pendingCard = createContentCard("Pending approvals");
		dashboardPendingPlaceholder = createDashboardPlaceholder(
			"No pending approvals right now."
		);
		dashboardPendingList = new ListView<>(dashboardPendingItems);
		dashboardPendingList.setPlaceholder(dashboardPendingPlaceholder);
		configureDashboardListView(dashboardPendingList);
		dashboardPendingList.setCellFactory(list ->
			new ListCell<>() {
				@Override
				protected void updateItem(
					DashboardMetrics.PendingApproval item,
					boolean empty
				) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						return;
					}
					setText(describePending(item));
					setGraphic(null);
					setStyle(
						"-fx-text-fill: #111111; -fx-padding: 6 0 6 0; -fx-background-color: transparent;"
					);
				}
			}
		);
		VBox.setVgrow(dashboardPendingList, Priority.ALWAYS);
		pendingCard.getChildren().add(dashboardPendingList);
		HBox.setHgrow(pendingCard, Priority.ALWAYS);

		VBox chartCard = createContentCard("Utilization mix");
		utilizationPieChart = new PieChart();
		dashboardBookedSlice = new PieChart.Data("Booked", 0);
		dashboardIdleSlice = new PieChart.Data("Idle", 0);
		utilizationPieChart
			.getData()
			.setAll(dashboardBookedSlice, dashboardIdleSlice);
		utilizationPieChart.setLegendVisible(false);
		utilizationPieChart.setLabelsVisible(false);
		utilizationPieChart.setClockwise(true);
		utilizationPieChart.setStartAngle(90);
		utilizationPieChart.setStyle("-fx-background-color: transparent;");
		utilizationPieChart.setMinHeight(220);
		VBox.setVgrow(utilizationPieChart, Priority.ALWAYS);
		dashboardUtilizationDetailLabel = new Label(
			"No utilization data for this window."
		);
		dashboardUtilizationDetailLabel.setStyle(
			"-fx-text-fill: #444444; -fx-font-size: 12px;"
		);
		chartCard
			.getChildren()
			.addAll(utilizationPieChart, dashboardUtilizationDetailLabel);
		HBox.setHgrow(chartCard, Priority.SOMETIMES);

		contentRow.getChildren().addAll(upcomingCard, pendingCard, chartCard);
		root.getChildren().add(contentRow);

		Tab tab = new Tab("Overview", root);
		tab.setClosable(false);
		applyPieChartMonochromeStyle(utilizationPieChart);
		refreshDashboardMetrics();
		return tab;
	}

	private Tab buildRoomsTab() {
		roomTable = new TableView<>();
		roomTable.setItems(roomItems);
		roomTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);

		TableColumn<Room, String> nameCol = new TableColumn<>("Name");
		nameCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getName()
			)
		);

		TableColumn<Room, Integer> capacityCol = new TableColumn<>("Capacity");
		capacityCol.setCellValueFactory(new PropertyValueFactory<>("capacity"));

		TableColumn<Room, String> descCol = new TableColumn<>("Description");
		descCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getDescription()
			)
		);

		roomTable.getColumns().setAll(List.of(nameCol, capacityCol, descCol));

		Button refresh = new Button("Refresh");
		refresh.setOnAction(event -> refreshRooms());

		Button add = new Button("Add Room");
		add.setOnAction(event -> showRoomDialog(null));

		Button edit = new Button("Edit Room");
		edit.setOnAction(event -> {
			Room selected = roomTable.getSelectionModel().getSelectedItem();
			if (selected != null) {
				showRoomDialog(selected);
			}
		});

		Button delete = new Button("Delete Room");
		delete.setOnAction(event -> {
			Room selected = roomTable.getSelectionModel().getSelectedItem();
			if (selected != null) {
				confirmDeleteRoom(selected);
			}
		});

		boolean canManageRooms = currentUser.getRole().canManageRooms();
		add.setDisable(!canManageRooms);
		if (canManageRooms) {
			edit
				.disableProperty()
				.bind(
					roomTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
			delete
				.disableProperty()
				.bind(
					roomTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
		} else {
			edit.setDisable(true);
			delete.setDisable(true);
		}

		ToolBar actions = new ToolBar(refresh, add, edit, delete);

		VBox content = new VBox(12, roomTable, actions);
		VBox.setVgrow(roomTable, Priority.ALWAYS);

		Tab tab = new Tab("Rooms", content);
		tab.setClosable(false);
		return tab;
	}

	private Tab buildBookingsTab() {
		bookingTable = new TableView<>();
		bookingTable.setItems(bookingItems);
		bookingTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		bookingTable
			.getSelectionModel()
			.setSelectionMode(SelectionMode.MULTIPLE);

		TableColumn<Booking, String> scheduleCol = new TableColumn<>(
			"Schedule"
		);
		scheduleCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				bookingDisplayName(data.getValue())
			)
		);
		scheduleCol.setSortable(false);

		TableColumn<Booking, String> roomCol = new TableColumn<>("Room");
		roomCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getRoom().getName()
			)
		);

		TableColumn<Booking, String> startCol = new TableColumn<>("Start");
		startCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getStart().format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<Booking, String> endCol = new TableColumn<>("End");
		endCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getEnd().format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<Booking, String> ownerCol = new TableColumn<>("Booked By");
		ownerCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getBookedBy()
			)
		);

		bookingTable
			.getColumns()
			.setAll(List.of(scheduleCol, roomCol, startCol, endCol, ownerCol));
		bookingTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				loadBookingAudit(newSelection);
				loadAttendees(newSelection);
			});
		bookingTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Booking>) change -> updateBulkActions()
			);

		attendeeTable = new TableView<>();
		attendeeTable.setItems(attendeeItems);
		attendeeTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		attendeePlaceholder = new Label("Select a booking to view attendees.");
		attendeeTable.setPlaceholder(attendeePlaceholder);
		attendeeTable.setPrefHeight(160);

		TableColumn<AttendanceSnapshot, String> attendeeUserCol =
			new TableColumn<>("Username");
		attendeeUserCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().username()
			)
		);

		TableColumn<AttendanceSnapshot, String> attendeeStatusCol =
			new TableColumn<>("Status");
		attendeeStatusCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().status().name()
			)
		);

		TableColumn<AttendanceSnapshot, String> attendeeRespondedCol =
			new TableColumn<>("Responded");
		attendeeRespondedCol.setCellValueFactory(data -> {
			var respondedAt = data.getValue().respondedAt();
			String value = respondedAt == null
				? "-"
				: respondedAt.format(DATE_TIME_FORMAT);
			return new javafx.beans.property.SimpleStringProperty(value);
		});

		TableColumn<AttendanceSnapshot, String> attendeeOwnerCol =
			new TableColumn<>("Owner");
		attendeeOwnerCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().owner() ? "Yes" : ""
			)
		);

		attendeeTable
			.getColumns()
			.setAll(
				List.of(
					attendeeUserCol,
					attendeeStatusCol,
					attendeeRespondedCol,
					attendeeOwnerCol
				)
			);

		Label attendeeHeader = new Label("Attendees");
		attendeeHeader.setStyle("-fx-font-weight: bold;");

		Button refreshAttendeesButton = new Button("Refresh Attendees");
		refreshAttendeesButton.setOnAction(event ->
			loadAttendees(bookingTable.getSelectionModel().getSelectedItem())
		);

		inviteAttendeesButton = new Button("Invite Attendees");
		inviteAttendeesButton.setOnAction(event -> {
			Booking selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showInviteDialog(selected);
			}
		});

		acceptInviteButton = new Button("RSVP Accept");
		acceptInviteButton.setOnAction(event -> {
			Booking selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				respondToInvitation(selected, AttendanceStatus.ACCEPTED);
			}
		});

		declineInviteButton = new Button("RSVP Decline");
		declineInviteButton.setOnAction(event -> {
			Booking selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				respondToInvitation(selected, AttendanceStatus.DECLINED);
			}
		});

		remindAttendeesButton = new Button("Send Reminder");
		remindAttendeesButton.setOnAction(event -> {
			Booking selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showReminderDialog(selected);
			}
		});

		ToolBar attendeeActions = new ToolBar(
			refreshAttendeesButton,
			inviteAttendeesButton,
			acceptInviteButton,
			declineInviteButton,
			remindAttendeesButton
		);

		VBox attendeeSection = new VBox(
			6,
			attendeeHeader,
			attendeeTable,
			attendeeActions
		);
		updateAttendeeButtons(null);

		bookingAuditTable = new TableView<>();
		bookingAuditTable.setItems(bookingAuditItems);
		bookingAuditTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		bookingAuditPlaceholder = new Label(
			"Select a booking to view history."
		);
		bookingAuditTable.setPlaceholder(bookingAuditPlaceholder);

		TableColumn<AuditLogEntry, String> changedCol = new TableColumn<>(
			"Changed"
		);
		changedCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getOccurredAt().format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<AuditLogEntry, String> auditActorCol = new TableColumn<>(
			"Actor"
		);
		auditActorCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getActor()
			)
		);

		TableColumn<AuditLogEntry, String> auditActionCol = new TableColumn<>(
			"Action"
		);
		auditActionCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getAction()
			)
		);

		TableColumn<AuditLogEntry, String> fieldCol = new TableColumn<>(
			"Field"
		);
		fieldCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				nullToEmpty(data.getValue().getFieldName())
			)
		);

		TableColumn<AuditLogEntry, String> oldValueCol = new TableColumn<>(
			"Old Value"
		);
		oldValueCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				nullToEmpty(data.getValue().getOldValue())
			)
		);

		TableColumn<AuditLogEntry, String> newValueCol = new TableColumn<>(
			"New Value"
		);
		newValueCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				nullToEmpty(data.getValue().getNewValue())
			)
		);

		bookingAuditTable
			.getColumns()
			.setAll(
				List.of(
					changedCol,
					auditActorCol,
					auditActionCol,
					fieldCol,
					oldValueCol,
					newValueCol
				)
			);
		Label auditHeader = new Label("Audit History");
		auditHeader.setStyle("-fx-font-weight: bold;");
		VBox auditSection = new VBox(6, auditHeader, bookingAuditTable);
		bookingAuditTable.setPrefHeight(180);

		Button refresh = new Button("Refresh");
		refresh.setOnAction(event -> refreshBookings());

		Button add = new Button("Create Booking");
		add.setOnAction(event -> showBookingDialog(null));

		Button edit = new Button("Update Booking");
		edit.setOnAction(event -> {
			Booking selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showBookingDialog(selected);
			}
		});

		Button delete = new Button("Cancel Booking");
		delete.setOnAction(event -> {
			Booking selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				confirmDeleteBooking(selected);
			}
		});

		bulkCancelButton = new Button("Cancel Selected");
		bulkCancelButton.setOnAction(event -> handleBulkCancelBookings());
		bulkCancelButton.setDisable(true);

		Button exportCsv = new Button("Export CSV");
		exportCsv.setOnAction(event -> handleExport(".csv", "CSV Files (*.csv)")
		);

		Button exportXlsx = new Button("Export Excel");
		exportXlsx.setOnAction(event ->
			handleExport(".xlsx", "Excel Files (*.xlsx)")
		);

		Button importButton = new Button("Import Bookings");
		importButton.setOnAction(event -> handleImport());
		importButton.setDisable(currentUser.getRole() == Role.GUEST);

		boolean canCreate = currentUser.getRole() != Role.GUEST;
		add.setDisable(!canCreate);

		boolean canModify = currentUser.getRole() != Role.GUEST;
		if (canModify) {
			edit
				.disableProperty()
				.bind(
					bookingTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
			delete
				.disableProperty()
				.bind(
					bookingTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
		} else {
			edit.setDisable(true);
			delete.setDisable(true);
			bulkCancelButton.setDisable(true);
		}

		exportCsv
			.disableProperty()
			.bind(Bindings.isEmpty(bookingTable.getItems()));
		exportXlsx
			.disableProperty()
			.bind(Bindings.isEmpty(bookingTable.getItems()));

		ToolBar actions = new ToolBar(
			refresh,
			add,
			edit,
			delete,
			bulkCancelButton,
			new Separator(),
			exportCsv,
			exportXlsx,
			importButton
		);

		VBox content = new VBox(
			12,
			bookingTable,
			attendeeSection,
			auditSection,
			actions
		);
		VBox.setVgrow(bookingTable, Priority.ALWAYS);

		Tab tab = new Tab("Bookings", content);
		tab.setClosable(false);
		updateBulkActions();
		return tab;
	}

	private Tab buildUsageTab() {
		usageTable = new TableView<>();
		usageTable.setItems(usageItems);
		usageTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);

		TableColumn<RoomUsageSnapshot, String> roomCol = new TableColumn<>(
			"Room"
		);
		roomCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().room().getName()
			)
		);

		TableColumn<RoomUsageSnapshot, Integer> capacityCol = new TableColumn<>(
			"Capacity"
		);
		capacityCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleIntegerProperty(
				data.getValue().room().getCapacity()
			).asObject()
		);

		TableColumn<RoomUsageSnapshot, Integer> bookingCountCol =
			new TableColumn<>("Bookings");
		bookingCountCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleIntegerProperty(
				data.getValue().bookingCount()
			).asObject()
		);

		TableColumn<RoomUsageSnapshot, String> occupiedCol = new TableColumn<>(
			"Occupied"
		);
		occupiedCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				formatDurationMinutes(data.getValue().occupiedMinutes())
			)
		);

		TableColumn<RoomUsageSnapshot, String> idleCol = new TableColumn<>(
			"Idle"
		);
		idleCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				formatDurationMinutes(data.getValue().idleMinutes())
			)
		);

		TableColumn<RoomUsageSnapshot, String> utilizationCol =
			new TableColumn<>("Utilization");
		utilizationCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				formatPercentage(data.getValue().utilizationFraction())
			)
		);

		TableColumn<RoomUsageSnapshot, Integer> peakCol = new TableColumn<>(
			"Peak Concurrent"
		);
		peakCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleIntegerProperty(
				data.getValue().maxConcurrentBookings()
			).asObject()
		);

		usageTable
			.getColumns()
			.setAll(
				List.of(
					roomCol,
					capacityCol,
					bookingCountCol,
					occupiedCol,
					idleCol,
					utilizationCol,
					peakCol
				)
			);
		usageTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) ->
				populateUsageDetails(newSelection)
			);
		usageTable.setRowFactory(table ->
			new TableRow<>() {
				@Override
				protected void updateItem(
					RoomUsageSnapshot item,
					boolean empty
				) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setStyle("");
						return;
					}
					if (item.hasOverlaps()) {
						setStyle("-fx-background-color: rgba(244,67,54,0.15);");
						return;
					}
					if (
						item.windowMinutes() > 0 &&
						item.utilizationFraction() < 0.25
					) {
						setStyle(
							"-fx-background-color: rgba(25,118,210,0.12);"
						);
					} else {
						setStyle("");
					}
				}
			}
		);

		usageDetailTable = new TableView<>();
		usageDetailTable.setItems(usageDetailItems);
		usageDetailTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		usageDetailPlaceholder = new Label(
			"Select a room to inspect bookings."
		);
		usageDetailTable.setPlaceholder(usageDetailPlaceholder);
		usageDetailTable.setPrefHeight(180);

		TableColumn<RoomUsageSnapshot.BookingSlice, String> detailIdCol =
			new TableColumn<>("Booking");
		detailIdCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				bookingDisplayName(data.getValue().booking())
			)
		);
		detailIdCol.setSortable(false);

		TableColumn<RoomUsageSnapshot.BookingSlice, String> detailWindowCol =
			new TableColumn<>("Window");
		detailWindowCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().sliceStart().format(DATE_TIME_FORMAT) +
				" -> " +
				data.getValue().sliceEnd().format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<RoomUsageSnapshot.BookingSlice, String> detailOwnerCol =
			new TableColumn<>("Booked By");
		detailOwnerCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().booking().getBookedBy()
			)
		);

		TableColumn<RoomUsageSnapshot.BookingSlice, String> detailStatusCol =
			new TableColumn<>("Status");
		detailStatusCol.setCellValueFactory(data -> {
			boolean clipStart = data.getValue().clippedStart();
			boolean clipEnd = data.getValue().clippedEnd();
			String status;
			if (clipStart && clipEnd) {
				status = "Trimmed ends";
			} else if (clipStart) {
				status = "Trimmed start";
			} else if (clipEnd) {
				status = "Trimmed end";
			} else {
				status = "";
			}
			return new javafx.beans.property.SimpleStringProperty(status);
		});

		usageDetailTable
			.getColumns()
			.setAll(
				List.of(
					detailIdCol,
					detailWindowCol,
					detailOwnerCol,
					detailStatusCol
				)
			);

		usageAlertList = new ListView<>();
		usageAlertList.setItems(usageAlertItems);
		usageAlertPlaceholder = new Label("Run analysis to view alerts.");
		usageAlertList.setPlaceholder(usageAlertPlaceholder);
		usageAlertList.setPrefHeight(120);

		DatePicker startPicker = new DatePicker(LocalDate.now());
		DatePicker endPicker = new DatePicker(LocalDate.now());
		TextField startTimeField = new TextField("08:00");
		TextField endTimeField = new TextField("18:00");
		Button analyzeButton = new Button("Analyze");
		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		analyzeButton.setOnAction(event -> {
			try {
				LocalDate startDate = Optional.ofNullable(
					startPicker.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("Start date required")
				);
				LocalDate endDate = Optional.ofNullable(
					endPicker.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("End date required")
				);
				LocalTime startTime = parseTime(startTimeField.getText());
				LocalTime endTime = parseTime(endTimeField.getText());
				runUsageAnalysis(startDate, endDate, startTime, endTime);
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
			}
		});

		HBox controls = new HBox(8);
		controls.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		controls
			.getChildren()
			.addAll(
				new Label("Start Date"),
				startPicker,
				new Label("Start Time"),
				startTimeField,
				new Label("End Date"),
				endPicker,
				new Label("End Time"),
				endTimeField,
				analyzeButton
			);

		usageSummaryLabel = new Label(
			"Choose a range and click Analyze to compare rooms."
		);
		usageSummaryLabel.setWrapText(true);

		Label detailHeader = new Label("Room Timeline");
		detailHeader.setStyle("-fx-font-weight: bold;");
		VBox detailSection = new VBox(6, detailHeader, usageDetailTable);

		Label alertHeader = new Label("Alerts");
		alertHeader.setStyle("-fx-font-weight: bold;");
		VBox alertSection = new VBox(6, alertHeader, usageAlertList);

		VBox content = new VBox(
			12,
			controls,
			errorLabel,
			usageSummaryLabel,
			usageTable,
			detailSection,
			alertSection
		);
		VBox.setVgrow(usageTable, Priority.ALWAYS);
		VBox.setVgrow(detailSection, Priority.NEVER);
		VBox.setVgrow(alertSection, Priority.NEVER);

		Tab tab = new Tab("Timetable", content);
		tab.setClosable(false);

		Platform.runLater(() -> {
			try {
				if (
					startPicker.getValue() != null &&
					endPicker.getValue() != null
				) {
					runUsageAnalysis(
						startPicker.getValue(),
						endPicker.getValue(),
						parseTime(startTimeField.getText()),
						parseTime(endTimeField.getText())
					);
				}
			} catch (RuntimeException ex) {
				LOG.debug(
					"Initial usage analysis skipped: %s",
					ex.getMessage()
				);
			}
		});

		return tab;
	}

	private Tab buildUsersTab() {
		boolean canView =
			currentUser.getRole().canManageUsers() ||
			currentUser.getRole() == Role.SCHEDULER;
		if (!canView) {
			return null;
		}

		userTable = new TableView<>();
		userTable.setItems(userItems);
		userTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);

		TableColumn<User, String> roleCol = new TableColumn<>("Role");
		roleCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getRole().name()
			)
		);

		TableColumn<User, String> usernameCol = new TableColumn<>("Username");
		usernameCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getUsername()
			)
		);

		userTable.getColumns().setAll(List.of(roleCol, usernameCol));
		userTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) ->
				loadUserAudit(newSelection)
			);

		userAuditTable = new TableView<>();
		userAuditTable.setItems(userAuditItems);
		userAuditTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		userAuditPlaceholder = new Label(
			currentUser.getRole().canManageUsers()
				? "Select a user to view history."
				: "Select a user to view personal history."
		);
		userAuditTable.setPlaceholder(userAuditPlaceholder);

		TableColumn<AuditLogEntry, String> userChangedCol = new TableColumn<>(
			"Changed"
		);
		userChangedCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getOccurredAt().format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<AuditLogEntry, String> userActorCol = new TableColumn<>(
			"Actor"
		);
		userActorCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getActor()
			)
		);

		TableColumn<AuditLogEntry, String> userActionCol = new TableColumn<>(
			"Action"
		);
		userActionCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getAction()
			)
		);

		TableColumn<AuditLogEntry, String> userFieldCol = new TableColumn<>(
			"Field"
		);
		userFieldCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				nullToEmpty(data.getValue().getFieldName())
			)
		);

		TableColumn<AuditLogEntry, String> userOldCol = new TableColumn<>(
			"Old Value"
		);
		userOldCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				nullToEmpty(data.getValue().getOldValue())
			)
		);

		TableColumn<AuditLogEntry, String> userNewCol = new TableColumn<>(
			"New Value"
		);
		userNewCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				nullToEmpty(data.getValue().getNewValue())
			)
		);

		userAuditTable
			.getColumns()
			.setAll(
				List.of(
					userChangedCol,
					userActorCol,
					userActionCol,
					userFieldCol,
					userOldCol,
					userNewCol
				)
			);
		Label userAuditHeader = new Label("Audit History");
		userAuditHeader.setStyle("-fx-font-weight: bold;");
		VBox userAuditSection = new VBox(6, userAuditHeader, userAuditTable);
		userAuditTable.setPrefHeight(180);

		Button refresh = new Button("Refresh");
		refresh.setOnAction(event -> refreshUsers());

		Button add = new Button("Create User");
		add.setOnAction(event -> showUserDialog());

		Button changeRole = new Button("Change Role");
		changeRole.setOnAction(event -> {
			User selected = userTable.getSelectionModel().getSelectedItem();
			if (selected != null) {
				showRoleChangeDialog(selected);
			}
		});

		Button delete = new Button("Delete User");
		delete.setOnAction(event -> {
			User selected = userTable.getSelectionModel().getSelectedItem();
			if (selected != null) {
				confirmDeleteUser(selected);
			}
		});

		boolean canManageUsers = currentUser.getRole().canManageUsers();
		add.setDisable(!canManageUsers);
		if (canManageUsers) {
			changeRole
				.disableProperty()
				.bind(
					userTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
			delete
				.disableProperty()
				.bind(
					userTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
		} else {
			changeRole.setDisable(true);
			delete.setDisable(true);
		}

		ToolBar actions = new ToolBar(refresh, add, changeRole, delete);

		VBox content = new VBox(12, userTable, userAuditSection, actions);
		VBox.setVgrow(userTable, Priority.ALWAYS);

		Tab tab = new Tab("Users", content);
		tab.setClosable(false);
		return tab;
	}

	private Tab buildNotificationsTab() {
		notificationList = new ListView<>();
		notificationList.setItems(notificationItems);
		notificationList.setCellFactory(view ->
			new ListCell<>() {
				@Override
				protected void updateItem(
					NotificationMessage item,
					boolean empty
				) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						return;
					}
					String timestamp = item
						.getCreatedAt()
						.format(DATE_TIME_FORMAT);
					String header = item.getSubject() + " (" + timestamp + ")";
					setText(header + System.lineSeparator() + item.getBody());
				}
			}
		);
		notificationPlaceholder = new Label("No notifications yet.");
		notificationList.setPlaceholder(notificationPlaceholder);
		notificationList.setPrefHeight(360);

		Button refreshButton = new Button("Refresh");
		refreshButton.setOnAction(event -> refreshNotifications());

		Button markAllRead = new Button("Mark All Read");
		markAllRead.setOnAction(event -> {
			if (currentUser != null) {
				schedulerSystem.clearNotifications(currentUser);
				refreshNotifications();
			}
		});

		ToolBar toolbar = new ToolBar(refreshButton, markAllRead);

		VBox content = new VBox(12, notificationList, toolbar);
		VBox.setVgrow(notificationList, Priority.ALWAYS);

		Tab tab = new Tab("Notifications", content);
		tab.setClosable(false);
		return tab;
	}

	private void refreshRooms() {
		roomItems.setAll(schedulerSystem.listRooms());
	}

	private void refreshBookings() {
		bookingItems.setAll(schedulerSystem.listBookings(currentUser));
		if (bookingTable != null) {
			Booking selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			loadBookingAudit(selected);
			loadAttendees(selected);
		}
		refreshNotifications();
		rerunUsageAnalysis();
		updateBulkActions();
		refreshDashboardMetrics();
	}

	private void refreshUsers() {
		if (userTable != null) {
			try {
				userItems.setAll(schedulerSystem.listUsers(currentUser));
			} catch (SecurityException ignored) {
				userItems.clear();
			}
			loadUserAudit(userTable.getSelectionModel().getSelectedItem());
		}
	}

	private void selectUserByUsername(String username) {
		if (userTable == null || username == null) {
			return;
		}
		for (User user : userItems) {
			if (user.getUsername().equalsIgnoreCase(username)) {
				userTable.getSelectionModel().select(user);
				userTable.scrollTo(user);
				break;
			}
		}
	}

	private void refreshNotifications() {
		if (notificationList == null || currentUser == null) {
			return;
		}
		notificationItems.setAll(
			schedulerSystem.listNotifications(currentUser)
		);
		if (notificationItems.isEmpty()) {
			notificationPlaceholder.setText("No notifications yet.");
		} else {
			notificationPlaceholder.setText("You're all caught up.");
		}
	}

	private void refreshDashboardMetrics() {
		if (
			schedulerSystem == null ||
			currentUser == null ||
			dashboardUpcomingCountLabel == null
		) {
			return;
		}
		DashboardMetrics metrics = schedulerSystem.getDashboardMetrics(
			currentUser
		);
		if (dashboardRangeLabel != null) {
			String rangeText =
				"Window: " +
				metrics.rangeStart().format(DISPLAY_DATE_FORMAT) +
				" -> " +
				metrics.rangeEnd().format(DISPLAY_DATE_FORMAT);
			dashboardRangeLabel.setText(rangeText);
		}
		dashboardUpcomingCountLabel.setText(
			Integer.toString(metrics.upcomingCount())
		);
		dashboardPendingCountLabel.setText(
			Integer.toString(metrics.pendingCount())
		);
		dashboardUtilizationLabel.setText(
			formatPercentage(metrics.averageUtilization())
		);
		dashboardUpcomingItems.setAll(metrics.upcomingBookings());
		dashboardPendingItems.setAll(metrics.pendingApprovals());
		long bookedMinutes = metrics.occupiedMinutes();
		long idleMinutes = metrics.idleMinutes();
		long totalMinutes = bookedMinutes + idleMinutes;
		if (dashboardUserCountLabel != null) {
			dashboardUserCountLabel.setText(
				Integer.toString(metrics.totalUsers())
			);
		}
		if (dashboardRoomCountLabel != null) {
			dashboardRoomCountLabel.setText(
				Integer.toString(metrics.totalRooms())
			);
		}
		if (dashboardTodayBookingsLabel != null) {
			dashboardTodayBookingsLabel.setText(
				Integer.toString(metrics.schedulesToday())
			);
		}
		if (dashboardTodayCreatedLabel != null) {
			dashboardTodayCreatedLabel.setText(
				Integer.toString(metrics.schedulesCreatedToday())
			);
		}
		if (dashboardCapacityLabel != null) {
			String capacityText =
				metrics.currentCapacity() + " / " + metrics.maxCapacity();
			dashboardCapacityLabel.setText(capacityText);
		}
		if (dashboardUtilizationDetailLabel != null) {
			String detail = totalMinutes <= 0
				? "No utilization data for this window."
				: "Booked " +
				formatDurationMinutes(bookedMinutes) +
				" - Idle " +
				formatDurationMinutes(idleMinutes);
			dashboardUtilizationDetailLabel.setText(detail);
		}
		if (dashboardBookedSlice != null) {
			dashboardBookedSlice.setPieValue(Math.max(bookedMinutes, 0L));
		}
		if (dashboardIdleSlice != null) {
			dashboardIdleSlice.setPieValue(Math.max(idleMinutes, 0L));
		}
		if (utilizationPieChart != null) {
			applyPieChartMonochromeStyle(utilizationPieChart);
		}
	}

	private void runUsageAnalysis(
		LocalDate startDate,
		LocalDate endDate,
		LocalTime startTime,
		LocalTime endTime
	) {
		if (
			usageTable == null ||
			usageSummaryLabel == null ||
			usageAlertItems == null ||
			currentUser == null
		) {
			return;
		}
		usageStartDateValue = startDate;
		usageEndDateValue = endDate;
		usageStartTimeValue = startTime;
		usageEndTimeValue = endTime;
		List<RoomUsageSnapshot> snapshots = schedulerSystem.summarizeRoomUsage(
			currentUser,
			startDate,
			endDate,
			startTime,
			endTime
		);
		usageItems.setAll(snapshots);
		long windowMinutes = java.time.Duration.between(
			startDate.atTime(startTime),
			endDate.atTime(endTime)
		).toMinutes();
		if (!snapshots.isEmpty()) {
			windowMinutes = snapshots.get(0).windowMinutes();
		}
		updateUsageAlerts(snapshots);
		if (snapshots.isEmpty()) {
			usageDetailItems.clear();
			if (usageDetailPlaceholder != null) {
				usageDetailPlaceholder.setText(
					"No bookings within the selected window."
				);
			}
			usageSummaryLabel.setText(
				buildUsageSummary(
					startDate,
					endDate,
					startTime,
					endTime,
					snapshots,
					windowMinutes
				)
			);
			return;
		}
		if (usageDetailPlaceholder != null) {
			usageDetailPlaceholder.setText(
				"Select a room to inspect bookings."
			);
		}
		usageSummaryLabel.setText(
			buildUsageSummary(
				startDate,
				endDate,
				startTime,
				endTime,
				snapshots,
				windowMinutes
			)
		);
		usageTable.getSelectionModel().selectFirst();
		setStatus("Calculated room usage insights.");
	}

	private void updateUsageAlerts(List<RoomUsageSnapshot> snapshots) {
		usageAlertItems.clear();
		if (snapshots.isEmpty()) {
			if (usageAlertPlaceholder != null) {
				usageAlertPlaceholder.setText("Run analysis to view alerts.");
			}
			return;
		}
		List<String> alerts = new ArrayList<>();
		for (RoomUsageSnapshot snapshot : snapshots) {
			double utilization = snapshot.utilizationFraction();
			if (snapshot.hasOverlaps()) {
				alerts.add(
					snapshot.room().getName() +
					" has overlapping bookings (peak " +
					snapshot.maxConcurrentBookings() +
					")."
				);
			}
			if (snapshot.windowMinutes() > 0 && utilization < 0.25) {
				alerts.add(
					snapshot.room().getName() +
					" utilized " +
					formatPercentage(utilization) +
					" across " +
					snapshot.bookingCount() +
					(snapshot.bookingCount() == 1 ? " booking." : " bookings.")
				);
			} else if (
				snapshot.windowMinutes() > 0 &&
				utilization > 0.85 &&
				!snapshot.hasOverlaps()
			) {
				alerts.add(
					snapshot.room().getName() +
					" near capacity at " +
					formatPercentage(utilization) +
					"."
				);
			}
		}
		if (alerts.isEmpty()) {
			if (usageAlertPlaceholder != null) {
				usageAlertPlaceholder.setText(
					"No alerts for the selected window."
				);
			}
			return;
		}
		usageAlertItems.setAll(alerts);
		if (usageAlertPlaceholder != null) {
			usageAlertPlaceholder.setText("");
		}
	}

	private void populateUsageDetails(RoomUsageSnapshot snapshot) {
		if (usageDetailTable == null) {
			return;
		}
		usageDetailItems.clear();
		if (snapshot == null) {
			if (usageDetailPlaceholder != null) {
				usageDetailPlaceholder.setText(
					"Select a room to inspect bookings."
				);
			}
			return;
		}
		if (snapshot.bookingSlices().isEmpty()) {
			if (usageDetailPlaceholder != null) {
				usageDetailPlaceholder.setText(
					"Room has no bookings in the selected window."
				);
			}
			return;
		}
		usageDetailItems.setAll(snapshot.bookingSlices());
	}

	private String buildUsageSummary(
		LocalDate startDate,
		LocalDate endDate,
		LocalTime startTime,
		LocalTime endTime,
		List<RoomUsageSnapshot> snapshots,
		long windowMinutes
	) {
		String range = startDate.equals(endDate)
			? startDate + " " + startTime + " - " + endTime
			: startDate + " " + startTime + " to " + endDate + " " + endTime;
		if (snapshots.isEmpty() || windowMinutes <= 0) {
			return "No bookings found for " + range + ".";
		}
		double averageUtilization = snapshots
			.stream()
			.mapToDouble(RoomUsageSnapshot::utilizationFraction)
			.average()
			.orElse(0.0);
		int overlapCount = (int) snapshots
			.stream()
			.filter(RoomUsageSnapshot::hasOverlaps)
			.count();
		RoomUsageSnapshot lowest = snapshots
			.stream()
			.min(
				Comparator.comparingDouble(
					RoomUsageSnapshot::utilizationFraction
				)
			)
			.orElse(null);
		StringBuilder builder = new StringBuilder();
		builder
			.append("Window: ")
			.append(range)
			.append(". Avg utilization ")
			.append(formatPercentage(averageUtilization))
			.append(". ");
		if (lowest != null) {
			builder
				.append("Lowest: ")
				.append(lowest.room().getName())
				.append(" at ")
				.append(formatPercentage(lowest.utilizationFraction()))
				.append(". ");
		}
		if (overlapCount > 0) {
			builder
				.append(overlapCount)
				.append(" room")
				.append(overlapCount == 1 ? "" : "s")
				.append(" with overlaps.");
		} else {
			builder.append("No overlapping bookings detected.");
		}
		return builder.toString().trim();
	}

	private void rerunUsageAnalysis() {
		if (
			usageStartDateValue == null ||
			usageEndDateValue == null ||
			usageStartTimeValue == null ||
			usageEndTimeValue == null
		) {
			return;
		}
		try {
			runUsageAnalysis(
				usageStartDateValue,
				usageEndDateValue,
				usageStartTimeValue,
				usageEndTimeValue
			);
		} catch (RuntimeException ex) {
			LOG.debug("Usage analysis refresh skipped: %s", ex.getMessage());
		}
	}

	private String formatDurationMinutes(long minutes) {
		if (minutes <= 0) {
			return "0m";
		}
		long hours = minutes / 60;
		long remaining = minutes % 60;
		if (hours > 0 && remaining > 0) {
			return hours + "h " + remaining + "m";
		}
		if (hours > 0) {
			return hours + "h";
		}
		return remaining + "m";
	}

	private String formatPercentage(double fraction) {
		double percentage = Math.max(0.0, fraction) * 100.0;
		if (percentage >= 100.0) {
			return String.format(Locale.ROOT, "%.0f%%", percentage);
		}
		return String.format(Locale.ROOT, "%.1f%%", percentage);
	}

	private Label createMetricValueLabel() {
		Label value = new Label("--");
		value.setStyle(
			"-fx-text-fill: #000000; -fx-font-size: 32px; -fx-font-weight: bold;"
		);
		return value;
	}

	private VBox createStatCard(
		String title,
		Label valueLabel,
		String subtitle
	) {
		Label heading = new Label(title);
		heading.setStyle(
			"-fx-text-fill: #111111; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		Label caption = new Label(subtitle);
		caption.setStyle("-fx-text-fill: #666666; -fx-font-size: 12px;");
		VBox card = new VBox(8, heading, valueLabel, caption);
		card.setPadding(new Insets(18));
		card.setStyle(
			"-fx-background-color: #ffffff;" +
			"-fx-border-color: #000000;" +
			"-fx-border-width: 1;" +
			"-fx-background-radius: 0;" +
			"-fx-border-radius: 0;" +
			"-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.18), 18, 0, 0, 8);"
		);
		card.setMinWidth(220);
		return card;
	}

	private VBox createContentCard(String title) {
		Label heading = new Label(title);
		heading.setStyle(
			"-fx-text-fill: #000000; -fx-font-size: 14px; -fx-font-weight: bold;"
		);
		VBox container = new VBox(12);
		container.setPadding(new Insets(18));
		container.setStyle(
			"-fx-background-color: #ffffff;" +
			"-fx-border-color: #000000;" +
			"-fx-border-width: 1;" +
			"-fx-background-radius: 0;" +
			"-fx-border-radius: 0;" +
			"-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.18), 18, 0, 0, 8);"
		);
		container.getChildren().add(heading);
		return container;
	}

	private Label createDashboardPlaceholder(String message) {
		Label placeholder = new Label(message);
		placeholder.setStyle("-fx-text-fill: #666666; -fx-font-size: 12px;");
		placeholder.setWrapText(true);
		return placeholder;
	}

	private void configureDashboardListView(ListView<?> list) {
		list.setPrefHeight(260);
		list.setFocusTraversable(false);
		list.setStyle(
			"-fx-background-color: transparent;" +
			"-fx-control-inner-background: #ffffff;" +
			"-fx-border-color: transparent;" +
			"-fx-selection-bar: #111111;" +
			"-fx-selection-bar-text: #ffffff;"
		);
	}

	private void applyPieChartMonochromeStyle(PieChart chart) {
		if (chart == null) {
			return;
		}
		Platform.runLater(() -> {
			String[] palette = { "#111111", "#666666", "#b0b0b0", "#dedede" };
			int index = 0;
			for (PieChart.Data slice : chart.getData()) {
				if (slice.getNode() != null) {
					String color = palette[index % palette.length];
					slice.getNode().setStyle("-fx-pie-color: " + color + ";");
				}
				index++;
			}
		});
	}

	private String describePending(DashboardMetrics.PendingApproval entry) {
		StringBuilder builder = new StringBuilder();
		if (entry.awaitingUserResponse()) {
			builder.append("Awaiting your response");
		} else {
			builder
				.append(entry.pendingCount())
				.append(" pending ")
				.append(entry.pendingCount() == 1 ? "approval" : "approvals");
		}
		builder.append(System.lineSeparator());
		builder.append(bookingDisplayName(entry.booking()));
		String owner = entry.booking().getBookedBy();
		if (
			entry.awaitingUserResponse() &&
			currentUser != null &&
			owner.equalsIgnoreCase(currentUser.getUsername())
		) {
			return builder.toString();
		}
		builder.append(System.lineSeparator());
		builder.append(
			entry.awaitingUserResponse() ? "Organized by " : "Owner: "
		);
		builder.append(owner);
		return builder.toString();
	}

	private void handleExport(String extension, String description) {
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Export Bookings");
		chooser
			.getExtensionFilters()
			.setAll(
				new FileChooser.ExtensionFilter(description, "*" + extension)
			);
		File selected = chooser.showSaveDialog(primaryStage);
		if (selected == null) {
			return;
		}
		File target = ensureExtension(selected, extension);
		try {
			int count = schedulerSystem.exportBookings(
				currentUser,
				target.toPath()
			);
			setStatus(
				"Exported " + count + " booking(s) to " + target.getName()
			);
			Alert alert = new Alert(Alert.AlertType.INFORMATION);
			alert.setTitle("Export Complete");
			alert.setHeaderText("Export Complete");
			alert.setContentText(
				"Saved " + count + " booking(s) to\n" + target.getAbsolutePath()
			);
			alert.showAndWait();
		} catch (IOException | RuntimeException ex) {
			showError("Export Failed", ex.getMessage());
		}
	}

	private void handleImport() {
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Import Bookings");
		chooser
			.getExtensionFilters()
			.setAll(
				new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"),
				new FileChooser.ExtensionFilter(
					"Excel Files (*.xlsx)",
					"*.xlsx"
				)
			);
		File selected = chooser.showOpenDialog(primaryStage);
		if (selected == null) {
			return;
		}
		try {
			BulkImportResult result = schedulerSystem.importBookings(
				currentUser,
				selected.toPath()
			);
			refreshBookings();
			StringBuilder status = new StringBuilder(
				"Imported " + result.successCount() + " booking(s)"
			);
			if (result.errorCount() > 0) {
				status
					.append(" with ")
					.append(result.errorCount())
					.append(" error(s)");
			} else if (result.warningCount() > 0) {
				status
					.append(" with ")
					.append(result.warningCount())
					.append(" warning(s)");
			}
			setStatus(status.toString());
			showImportResultDialog(selected, result);
		} catch (IOException | RuntimeException ex) {
			showError("Import Failed", ex.getMessage());
		}
	}

	private void showImportResultDialog(
		File sourceFile,
		BulkImportResult result
	) {
		Alert.AlertType type = result.hasErrors()
			? Alert.AlertType.WARNING
			: Alert.AlertType.INFORMATION;
		Alert alert = new Alert(type);
		alert.setTitle("Import Summary");
		String header = "Imported " + result.successCount() + " booking(s)";
		if (result.errorCount() > 0 || result.warningCount() > 0) {
			header +=
				" (" +
				result.errorCount() +
				" error(s), " +
				result.warningCount() +
				" warning(s))";
		}
		alert.setHeaderText(header);
		StringBuilder message = new StringBuilder();
		message
			.append("File: ")
			.append(sourceFile.getName())
			.append(System.lineSeparator());
		message
			.append("Format: ")
			.append(result.format())
			.append(System.lineSeparator());
		message
			.append("Processed rows: ")
			.append(result.processedRowCount())
			.append(System.lineSeparator())
			.append(System.lineSeparator());
		if (!result.createdBookings().isEmpty()) {
			message.append("Created bookings:").append(System.lineSeparator());
			appendBookings(message, result.createdBookings());
			message.append(System.lineSeparator());
		}
		if (!result.errors().isEmpty()) {
			message.append("Errors:").append(System.lineSeparator());
			appendIssues(message, result.errors());
			message.append(System.lineSeparator());
		}
		if (!result.warnings().isEmpty()) {
			message.append("Warnings:").append(System.lineSeparator());
			appendIssues(message, result.warnings());
		}
		TextArea details = new TextArea(message.toString().trim());
		details.setEditable(false);
		details.setWrapText(true);
		details.setPrefColumnCount(64);
		details.setPrefRowCount(12);
		alert.getDialogPane().setContent(details);
		alert.getDialogPane().setPrefWidth(520);
		alert.showAndWait();
	}

	private void appendBookings(StringBuilder builder, List<Booking> bookings) {
		int limit = Math.min(5, bookings.size());
		for (int i = 0; i < limit; i++) {
			builder
				.append("  - ")
				.append(formatBooking(bookings.get(i)))
				.append(System.lineSeparator());
		}
		int remaining = bookings.size() - limit;
		if (remaining > 0) {
			builder
				.append("  ... and ")
				.append(remaining)
				.append(" more")
				.append(System.lineSeparator());
		}
	}

	private void appendIssues(
		StringBuilder builder,
		List<BulkImportResult.Issue> issues
	) {
		int limit = Math.min(8, issues.size());
		for (int i = 0; i < limit; i++) {
			builder
				.append("  - ")
				.append(formatIssue(issues.get(i)))
				.append(System.lineSeparator());
		}
		int remaining = issues.size() - limit;
		if (remaining > 0) {
			builder
				.append("  ... and ")
				.append(remaining)
				.append(" more")
				.append(System.lineSeparator());
		}
	}

	private File ensureExtension(File file, String extension) {
		String lower = file.getName().toLowerCase(Locale.ROOT);
		String expected = extension.toLowerCase(Locale.ROOT);
		if (!lower.endsWith(expected)) {
			String baseName = file.getName() + extension;
			File parent = file.getParentFile();
			return parent == null
				? new File(baseName)
				: new File(parent, baseName);
		}
		return file;
	}

	private String formatIssue(BulkImportResult.Issue issue) {
		return issue.rowNumber() > 0
			? "Row " + issue.rowNumber() + ": " + issue.message()
			: issue.message();
	}

	private String bookingDisplayName(Booking booking) {
		LocalDateTime start = booking.getStart();
		LocalDateTime end = booking.getEnd();
		boolean sameDay = start.toLocalDate().equals(end.toLocalDate());
		StringBuilder builder = new StringBuilder();
		builder
			.append(start.format(DISPLAY_DATE_FORMAT))
			.append(' ')
			.append(start.format(TIME_FORMAT))
			.append(" - ");
		if (sameDay) {
			builder.append(end.format(TIME_FORMAT));
		} else {
			builder
				.append(end.format(DISPLAY_DATE_FORMAT))
				.append(' ')
				.append(end.format(TIME_FORMAT));
		}
		String relative = describeRelativeDate(start.toLocalDate());
		if (!relative.isEmpty()) {
			builder.append(" (").append(relative).append(')');
		}
		return builder.toString();
	}

	private String describeRelativeDate(LocalDate date) {
		long days = ChronoUnit.DAYS.between(LocalDate.now(), date);
		if (days == 0) {
			return "Today";
		}
		if (days == 1) {
			return "Tomorrow";
		}
		if (days == -1) {
			return "Yesterday";
		}
		if (days > 1) {
			return "In " + days + " days";
		}
		long pastDays = Math.abs(days);
		return pastDays == 1 ? "1 day ago" : pastDays + " days ago";
	}

	private String formatBooking(Booking booking) {
		return (
			booking.getRoom().getName() +
			" | " +
			bookingDisplayName(booking) +
			" | " +
			booking.getBookedBy()
		);
	}

	private void showRoomDialog(Room existing) {
		boolean creating = existing == null;
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle(creating ? "Add Room" : "Edit Room");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		TextField nameField = new TextField(creating ? "" : existing.getName());
		nameField.setPromptText("Name");
		nameField.setDisable(!creating);

		TextField capacityField = new TextField(
			creating ? "" : String.valueOf(existing.getCapacity())
		);
		capacityField.setPromptText("Capacity");

		TextField descriptionField = new TextField(
			creating ? "" : existing.getDescription()
		);
		descriptionField.setPromptText("Description");

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("Name"), nameField);
		grid.addRow(1, new Label("Capacity"), capacityField);
		grid.addRow(2, new Label("Description"), descriptionField);
		grid.add(errorLabel, 0, 3, 2, 1);
		dialog.getDialogPane().setContent(grid);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				String name = nameField.getText().trim();
				if (name.isEmpty()) {
					throw new IllegalArgumentException("Name is required");
				}
				int capacity = Integer.parseInt(capacityField.getText().trim());
				String description = descriptionField.getText().trim();
				if (creating) {
					schedulerSystem.createRoom(
						currentUser,
						name,
						capacity,
						description
					);
					setStatus("Created room " + name);
				} else {
					schedulerSystem.updateRoom(
						currentUser,
						name,
						capacity,
						description
					);
					setStatus("Updated room " + name);
				}
				refreshRooms();
				errorLabel.setText("");
			} catch (NumberFormatException ex) {
				errorLabel.setText("Capacity must be a number");
				event.consume();
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void confirmDeleteRoom(Room room) {
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Delete Room");
		alert.setHeaderText("Delete room " + room.getName() + "?");
		alert.setContentText("This action cannot be undone.");
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					try {
						schedulerSystem.deleteRoom(currentUser, room.getName());
						setStatus("Deleted room " + room.getName());
						refreshRooms();
					} catch (RuntimeException ex) {
						showError("Unable to delete room", ex.getMessage());
					}
				}
			});
	}

	private void showBookingDialog(Booking existing) {
		boolean creating = existing == null;
		Dialog<BookingForm> dialog = new Dialog<>();
		dialog.setTitle(creating ? "Create Booking" : "Update Booking");
		ButtonType okType = new ButtonType(
			creating ? "Create" : "Update",
			ButtonData.OK_DONE
		);
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(okType, ButtonType.CANCEL);

		ComboBox<Room> roomChoice = new ComboBox<>(
			FXCollections.observableArrayList(schedulerSystem.listRooms())
		);
		roomChoice.setDisable(!creating);
		if (creating && !roomChoice.getItems().isEmpty()) {
			roomChoice.getSelectionModel().selectFirst();
		}

		DatePicker startDate = new DatePicker();
		TextField startTime = new TextField();
		DatePicker endDate = new DatePicker();
		TextField endTime = new TextField();

		if (creating) {
			LocalDate today = LocalDate.now();
			startDate.setValue(today);
			endDate.setValue(today);
			startTime.setText("09:00");
			endTime.setText("10:00");
		} else {
			if (!roomChoice.getItems().contains(existing.getRoom())) {
				roomChoice.getItems().add(existing.getRoom());
			}
			roomChoice.getSelectionModel().select(existing.getRoom());
			startDate.setValue(existing.getStart().toLocalDate());
			startTime.setText(
				existing.getStart().toLocalTime().format(TIME_FORMAT)
			);
			endDate.setValue(existing.getEnd().toLocalDate());
			endTime.setText(
				existing.getEnd().toLocalTime().format(TIME_FORMAT)
			);
		}

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("Room"), roomChoice);
		grid.addRow(1, new Label("Start Date"), startDate);
		grid.addRow(2, new Label("Start Time"), startTime);
		grid.addRow(3, new Label("End Date"), endDate);
		grid.addRow(4, new Label("End Time"), endTime);
		grid.add(errorLabel, 0, 5, 2, 1);
		dialog.getDialogPane().setContent(grid);

		final BookingForm[] resultHolder = new BookingForm[1];
		Button okButton = (Button) dialog.getDialogPane().lookupButton(okType);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				Room room = creating
					? roomChoice.getValue()
					: existing.getRoom();
				if (room == null) {
					throw new IllegalArgumentException("Select a room");
				}
				LocalDate startD = Optional.ofNullable(
					startDate.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("Start date required")
				);
				LocalDate endD = Optional.ofNullable(
					endDate.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("End date required")
				);
				LocalTime startT = parseTime(startTime.getText());
				LocalTime endT = parseTime(endTime.getText());
				LocalDateTime start = LocalDateTime.of(startD, startT);
				LocalDateTime end = LocalDateTime.of(endD, endT);
				if (!start.isBefore(end)) {
					throw new IllegalArgumentException(
						"Start must be before end"
					);
				}
				resultHolder[0] = new BookingForm(room, start, end);
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.setResultConverter(button ->
			button == okType ? resultHolder[0] : null
		);

		dialog
			.showAndWait()
			.ifPresent(form -> {
				try {
					if (creating) {
						Booking created = schedulerSystem.createBooking(
							currentUser,
							form.room().getName(),
							form.start(),
							form.end()
						);
						setStatus(
							"Created booking " + bookingDisplayName(created)
						);
					} else {
						schedulerSystem.updateBooking(
							currentUser,
							existing.getId(),
							form.start(),
							form.end()
						);
						setStatus(
							"Updated booking " + bookingDisplayName(existing)
						);
					}
					refreshBookings();
				} catch (IllegalStateException conflict) {
					handleBookingConflict(creating, existing, form, conflict);
				} catch (RuntimeException ex) {
					showError("Booking error", ex.getMessage());
				}
			});
	}

	private void confirmDeleteBooking(Booking booking) {
		String displayName = bookingDisplayName(booking);
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Cancel Booking");
		alert.setHeaderText("Cancel booking " + displayName + "?");
		alert.setContentText(
			booking.getRoom().getName() + System.lineSeparator() + displayName
		);
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					try {
						schedulerSystem.cancelBooking(
							currentUser,
							booking.getId()
						);
						setStatus("Cancelled booking " + displayName);
						refreshBookings();
					} catch (RuntimeException ex) {
						showError("Unable to cancel booking", ex.getMessage());
					}
				}
			});
	}

	private void handleBulkCancelBookings() {
		if (bookingTable == null || currentUser == null) {
			return;
		}
		List<Booking> selected = new ArrayList<>(
			bookingTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}
		List<Booking> eligible = new ArrayList<>();
		List<Booking> omitted = new ArrayList<>();
		for (Booking candidate : selected) {
			if (candidate == null) {
				continue;
			}
			if (canBulkCancel(candidate)) {
				eligible.add(candidate);
			} else {
				omitted.add(candidate);
			}
		}
		if (eligible.isEmpty()) {
			Alert info = new Alert(Alert.AlertType.INFORMATION);
			info.setTitle("Bulk Cancel");
			info.setHeaderText("No bookings can be cancelled together.");
			info.setContentText(
				"Selected bookings require individual attention."
			);
			info.showAndWait();
			return;
		}
		Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
		confirm.setTitle("Cancel Bookings");
		confirm.setHeaderText(
			"Cancel " +
			eligible.size() +
			(eligible.size() == 1 ? " booking?" : " bookings?")
		);
		StringBuilder message = new StringBuilder();
		message
			.append("The following bookings will be cancelled:")
			.append(System.lineSeparator());
		appendBookings(message, eligible);
		if (!omitted.isEmpty()) {
			message.append(System.lineSeparator());
			message
				.append("Omitting ")
				.append(omitted.size())
				.append(omitted.size() == 1 ? " booking" : " bookings")
				.append(" that require individual attention.");
		}
		confirm.setContentText(message.toString().trim());
		confirm
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					List<UUID> ids = eligible
						.stream()
						.map(Booking::getId)
						.toList();
					try {
						BulkCancellationResult result =
							schedulerSystem.cancelBookings(currentUser, ids);
						refreshBookings();
						bookingTable.getSelectionModel().clearSelection();
						updateBulkActions();
						int cancelledCount = result.cancelled().size();
						int skippedCount = result.skipped().size();
						int omittedCount = omitted.size();
						StringBuilder status = new StringBuilder();
						status
							.append("Cancelled ")
							.append(cancelledCount)
							.append(
								cancelledCount == 1 ? " booking" : " bookings"
							);
						if (skippedCount > 0 || omittedCount > 0) {
							List<String> parts = new ArrayList<>();
							if (skippedCount > 0) {
								parts.add(skippedCount + " skipped");
							}
							if (omittedCount > 0) {
								parts.add(omittedCount + " omitted");
							}
							status
								.append(" (")
								.append(String.join(", ", parts))
								.append(')');
						}
						setStatus(status.toString());
						if (skippedCount > 0 || omittedCount > 0) {
							Alert summary = new Alert(
								Alert.AlertType.INFORMATION
							);
							summary.setTitle("Bulk Cancellation Summary");
							summary.setHeaderText(
								"Bulk cancellation completed with additional notes."
							);
							StringBuilder details = new StringBuilder();
							if (cancelledCount > 0) {
								details
									.append("Cancelled:")
									.append(System.lineSeparator());
								appendBookings(details, result.cancelled());
								details.append(System.lineSeparator());
							}
							if (skippedCount > 0) {
								details
									.append("Skipped:")
									.append(System.lineSeparator());
								result
									.skipped()
									.forEach((uuid, reason) ->
										details
											.append("  - ")
											.append(uuid)
											.append(" | ")
											.append(
												reason ==
													BulkCancellationResult.SkippedReason.NOT_FOUND
													? "Booking no longer exists"
													: "Insufficient permissions"
											)
											.append(System.lineSeparator())
									);
							}
							if (omittedCount > 0) {
								details.append(System.lineSeparator());
								details
									.append("Requires individual attention:")
									.append(System.lineSeparator());
								appendBookings(details, omitted);
							}
							summary.setContentText(details.toString().trim());
							summary.showAndWait();
						}
					} catch (RuntimeException ex) {
						showError("Unable to cancel bookings", ex.getMessage());
					}
				}
			});
	}

	private boolean canBulkCancel(Booking booking) {
		if (booking == null || currentUser == null) {
			return false;
		}
		if (currentUser.getRole().canManageAllBookings()) {
			return true;
		}
		return booking.isOwnedBy(currentUser.getUsername());
	}

	private void updateBulkActions() {
		if (bulkCancelButton == null || bookingTable == null) {
			return;
		}
		if (currentUser == null || currentUser.getRole() == Role.GUEST) {
			bulkCancelButton.setDisable(true);
			return;
		}
		boolean hasEligible = false;
		for (Booking booking : bookingTable
			.getSelectionModel()
			.getSelectedItems()) {
			if (booking != null && canBulkCancel(booking)) {
				hasEligible = true;
				break;
			}
		}
		bulkCancelButton.setDisable(!hasEligible);
	}

	private void showUserDialog() {
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Create User");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		TextField usernameField = new TextField();
		usernameField.setPromptText("Username");

		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText("Password");

		ComboBox<Role> roleChoice = new ComboBox<>(
			FXCollections.observableArrayList(Role.values())
		);
		roleChoice.getSelectionModel().select(Role.MEMBER);

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("Username"), usernameField);
		grid.addRow(1, new Label("Password"), passwordField);
		grid.addRow(2, new Label("Role"), roleChoice);
		grid.add(errorLabel, 0, 3, 2, 1);
		dialog.getDialogPane().setContent(grid);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				String username = usernameField.getText().trim();
				String password = passwordField.getText();
				Role role = roleChoice.getValue();
				if (username.isEmpty()) {
					throw new IllegalArgumentException("Username is required");
				}
				if (password.isEmpty()) {
					throw new IllegalArgumentException("Password is required");
				}
				schedulerSystem.createUser(
					currentUser,
					username,
					password,
					role
				);
				setStatus("Created user " + username);
				refreshUsers();
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void showRoleChangeDialog(User target) {
		if (!currentUser.getRole().canManageUsers()) {
			return;
		}
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Change Role");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		ComboBox<Role> roleChoice = new ComboBox<>(
			FXCollections.observableArrayList(Role.values())
		);
		roleChoice.getSelectionModel().select(target.getRole());

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("User"), new Label(target.getUsername()));
		grid.addRow(1, new Label("Role"), roleChoice);
		grid.add(errorLabel, 0, 2, 2, 1);
		dialog.getDialogPane().setContent(grid);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				Role selectedRole = roleChoice.getValue();
				if (selectedRole == null) {
					throw new IllegalArgumentException("Role is required");
				}
				schedulerSystem.updateUserRole(
					currentUser,
					target.getUsername(),
					selectedRole
				);
				refreshUsers();
				selectUserByUsername(target.getUsername());
				setStatus(
					"Updated role for " +
					target.getUsername() +
					" to " +
					selectedRole
				);
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void confirmDeleteUser(User user) {
		if (!currentUser.getRole().canManageUsers()) {
			return;
		}
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Delete User");
		alert.setHeaderText("Delete user " + user.getUsername() + "?");
		alert.setContentText("This action cannot be undone.");
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					try {
						schedulerSystem.deleteUser(
							currentUser,
							user.getUsername()
						);
						setStatus("Deleted user " + user.getUsername());
						refreshUsers();
					} catch (RuntimeException ex) {
						showError("Unable to delete user", ex.getMessage());
					}
				}
			});
	}

	private LocalTime parseTime(String text) {
		try {
			return LocalTime.parse(text.trim(), TIME_FORMAT);
		} catch (DateTimeParseException ex) {
			throw new IllegalArgumentException("Time must match HH:mm");
		}
	}

	private void setStatus(String message) {
		if (statusLabel != null) {
			statusLabel.setText(message);
		}
	}

	private void loadBookingAudit(Booking booking) {
		if (bookingAuditTable == null) {
			return;
		}
		bookingAuditPlaceholder.setText("Select a booking to view history.");
		if (booking == null) {
			bookingAuditItems.clear();
			return;
		}
		try {
			bookingAuditItems.setAll(
				schedulerSystem.getAuditHistoryForBooking(
					currentUser,
					booking.getId()
				)
			);
			if (bookingAuditItems.isEmpty()) {
				bookingAuditPlaceholder.setText("No changes recorded yet.");
			}
		} catch (SecurityException ex) {
			bookingAuditItems.clear();
			bookingAuditPlaceholder.setText(
				"You do not have permission to view this history."
			);
		}
	}

	private void loadAttendees(Booking booking) {
		if (attendeeTable == null || attendeePlaceholder == null) {
			return;
		}
		attendeeItems.clear();
		currentUserIsAttendee = false;
		currentUserAttendanceStatus = null;
		attendeePlaceholder.setText("Select a booking to view attendees.");
		if (booking == null) {
			updateAttendeeButtons(null);
			return;
		}
		try {
			List<AttendanceSnapshot> snapshots =
				schedulerSystem.listBookingAttendees(
					currentUser,
					booking.getId()
				);
			attendeeItems.setAll(snapshots);
			if (snapshots.isEmpty()) {
				attendeePlaceholder.setText("No attendees yet.");
			}
			snapshots
				.stream()
				.filter(snapshot ->
					snapshot
						.username()
						.equalsIgnoreCase(currentUser.getUsername())
				)
				.findFirst()
				.ifPresent(snapshot -> {
					currentUserIsAttendee = true;
					currentUserAttendanceStatus = snapshot.status();
				});
			updateAttendeeButtons(booking);
		} catch (SecurityException ex) {
			attendeeItems.clear();
			attendeePlaceholder.setText(
				"You do not have permission to view attendees."
			);
			updateAttendeeButtons(null);
		} catch (RuntimeException ex) {
			attendeeItems.clear();
			attendeePlaceholder.setText("Unable to load attendees.");
			updateAttendeeButtons(null);
		}
	}

	private void updateAttendeeButtons(Booking booking) {
		if (
			inviteAttendeesButton == null ||
			remindAttendeesButton == null ||
			acceptInviteButton == null ||
			declineInviteButton == null
		) {
			return;
		}
		boolean canManage = canManageAttendees(booking);
		inviteAttendeesButton.setDisable(!canManage);
		remindAttendeesButton.setDisable(!canManage);
		boolean canRespond = canRespondToInvitation(booking);
		boolean alreadyAccepted =
			currentUserAttendanceStatus == AttendanceStatus.ACCEPTED;
		boolean alreadyDeclined =
			currentUserAttendanceStatus == AttendanceStatus.DECLINED;
		acceptInviteButton.setDisable(!canRespond || alreadyAccepted);
		declineInviteButton.setDisable(!canRespond || alreadyDeclined);
	}

	private void showInviteDialog(Booking booking) {
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Invite Attendees");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		TextArea usernamesArea = new TextArea();
		usernamesArea.setPromptText(
			"Enter usernames separated by commas or new lines"
		);
		usernamesArea.setPrefRowCount(4);

		CheckBox autoAcceptBox = new CheckBox(
			"Automatically mark invitees as accepted"
		);

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		VBox content = new VBox(10);
		content
			.getChildren()
			.addAll(
				new Label("Usernames"),
				usernamesArea,
				autoAcceptBox,
				errorLabel
			);
		dialog.getDialogPane().setContent(content);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			List<String> usernames = parseUsernames(usernamesArea.getText());
			if (usernames.isEmpty()) {
				errorLabel.setText("Enter at least one username.");
				event.consume();
				return;
			}
			try {
				schedulerSystem.inviteAttendees(
					currentUser,
					booking.getId(),
					usernames,
					autoAcceptBox.isSelected()
				);
				setStatus(
					"Invited attendees to booking " +
					bookingDisplayName(booking)
				);
				loadAttendees(booking);
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void showReminderDialog(Booking booking) {
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Send Reminder");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		CheckBox includePendingBox = new CheckBox("Include pending attendees");

		Label noteLabel = new Label("Reminder note (optional)");
		TextArea noteArea = new TextArea();
		noteArea.setPrefRowCount(3);
		noteArea.setWrapText(true);

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		VBox content = new VBox(10);
		content
			.getChildren()
			.addAll(includePendingBox, noteLabel, noteArea, errorLabel);
		dialog.getDialogPane().setContent(content);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				schedulerSystem.sendBookingReminder(
					currentUser,
					booking.getId(),
					includePendingBox.isSelected(),
					noteArea.getText()
				);
				setStatus(
					"Sent reminder for booking " + bookingDisplayName(booking)
				);
				refreshNotifications();
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void respondToInvitation(Booking booking, AttendanceStatus status) {
		try {
			schedulerSystem.respondToInvitation(
				currentUser,
				booking.getId(),
				status
			);
			setStatus(
				"Updated RSVP to " +
				status.name().toLowerCase(Locale.ROOT) +
				" for booking " +
				bookingDisplayName(booking)
			);
			loadAttendees(booking);
			refreshNotifications();
		} catch (RuntimeException ex) {
			showError("Unable to update RSVP", ex.getMessage());
		}
	}

	private List<String> parseUsernames(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		String[] tokens = text.split("[\\n,]");
		List<String> result = new ArrayList<>();
		for (String token : tokens) {
			String trimmed = token.trim();
			if (!trimmed.isEmpty() && !result.contains(trimmed)) {
				result.add(trimmed);
			}
		}
		return result;
	}

	private boolean canManageAttendees(Booking booking) {
		if (booking == null || currentUser == null) {
			return false;
		}
		return (
			currentUser.getRole().canManageAllBookings() ||
			booking.getBookedBy().equalsIgnoreCase(currentUser.getUsername())
		);
	}

	private boolean canRespondToInvitation(Booking booking) {
		if (booking == null || currentUser == null) {
			return false;
		}
		if (booking.getBookedBy().equalsIgnoreCase(currentUser.getUsername())) {
			return false;
		}
		return currentUserIsAttendee;
	}

	private void loadUserAudit(User user) {
		if (userAuditTable == null) {
			return;
		}
		if (currentUser != null) {
			boolean canManage = currentUser.getRole().canManageUsers();
			userAuditPlaceholder.setText(
				canManage
					? "Select a user to view history."
					: "Select a user to view personal history."
			);
		}
		if (user == null) {
			userAuditItems.clear();
			return;
		}
		try {
			userAuditItems.setAll(
				schedulerSystem.getAuditHistoryForUser(
					currentUser,
					user.getUsername()
				)
			);
			if (userAuditItems.isEmpty()) {
				userAuditPlaceholder.setText("No changes recorded yet.");
			}
		} catch (SecurityException ex) {
			userAuditItems.clear();
			userAuditPlaceholder.setText(
				"You do not have permission to view this history."
			);
		}
	}

	private String nullToEmpty(String value) {
		return value == null ? "" : value;
	}

	private void handleBookingConflict(
		boolean creating,
		Booking existing,
		BookingForm requested,
		IllegalStateException conflict
	) {
		List<Booking> conflicts = schedulerSystem.findConflicts(
			requested.room().getName(),
			List.of(new TimeSlot(requested.start(), requested.end())),
			creating ? null : existing.getId()
		);
		List<ConflictResolutionSuggestion> suggestions = new ArrayList<>(
			schedulerSystem.suggestAlternatives(
				requested.room().getName(),
				requested.start(),
				requested.end(),
				creating ? null : existing.getId()
			)
		);
		if (!creating && existing != null) {
			suggestions.removeIf(
				suggestion ->
					suggestion.type() !=
						ConflictResolutionSuggestion.Type.ADJUST_TIME ||
					!suggestion
						.roomName()
						.equalsIgnoreCase(existing.getRoom().getName())
			);
		}
		showConflictResolutionDialog(
			creating,
			existing,
			requested,
			conflict.getMessage(),
			suggestions,
			conflicts
		);
	}

	private void showConflictResolutionDialog(
		boolean creating,
		Booking existing,
		BookingForm requested,
		String conflictMessage,
		List<ConflictResolutionSuggestion> suggestions,
		List<Booking> conflicts
	) {
		boolean canOverwrite = schedulerSystem.canOverwriteBookings(
			currentUser,
			conflicts
		);
		if (suggestions.isEmpty() && !canOverwrite) {
			showError(
				"Booking conflict",
				conflictMessage +
				System.lineSeparator() +
				"No automated alternatives were found."
			);
			return;
		}
		Dialog<ConflictResolutionSuggestion> dialog = new Dialog<>();
		dialog.setTitle("Resolve Booking Conflict");
		dialog.setHeaderText("Select an alternative to resolve the conflict.");
		ButtonType applyType = new ButtonType(
			"Apply Selection",
			ButtonData.OK_DONE
		);
		ButtonType overwriteType = new ButtonType(
			"Overwrite Existing",
			ButtonData.APPLY
		);
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(applyType, overwriteType, ButtonType.CLOSE);

		Label conflictLabel = new Label(conflictMessage);
		conflictLabel.setWrapText(true);

		ListView<ConflictResolutionSuggestion> listView = new ListView<>(
			FXCollections.observableArrayList(suggestions)
		);
		listView.setCellFactory(view ->
			new ListCell<>() {
				@Override
				protected void updateItem(
					ConflictResolutionSuggestion item,
					boolean empty
				) {
					super.updateItem(item, empty);
					setText(
						empty || item == null ? null : formatSuggestion(item)
					);
				}
			}
		);
		listView.setPrefHeight(
			Math.min(240, 64 + Math.max(suggestions.size(), 1) * 36)
		);
		listView.setDisable(suggestions.isEmpty());

		Label noSuggestionsLabel = new Label(
			suggestions.isEmpty() ? "No alternative times available." : ""
		);
		noSuggestionsLabel.setWrapText(true);
		noSuggestionsLabel.setVisible(suggestions.isEmpty());
		noSuggestionsLabel
			.managedProperty()
			.bind(noSuggestionsLabel.visibleProperty());

		VBox content = new VBox(
			10,
			conflictLabel,
			noSuggestionsLabel,
			listView
		);
		content.setPrefWidth(440);
		dialog.getDialogPane().setContent(content);

		Button applyButton = (Button) dialog
			.getDialogPane()
			.lookupButton(applyType);
		if (suggestions.isEmpty()) {
			applyButton.setDisable(true);
		} else {
			applyButton
				.disableProperty()
				.bind(
					listView.getSelectionModel().selectedItemProperty().isNull()
				);
		}

		Button overwriteButton = (Button) dialog
			.getDialogPane()
			.lookupButton(overwriteType);
		overwriteButton.setDisable(!canOverwrite);
		overwriteButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				schedulerSystem.overwriteBookings(currentUser, conflicts);
				applyOverwrite(creating, existing, requested);
				dialog.close();
			} catch (RuntimeException ex) {
				showError("Unable to overwrite bookings", ex.getMessage());
				event.consume();
			}
		});

		dialog.setResultConverter(button ->
			button == applyType
				? listView.getSelectionModel().getSelectedItem()
				: null
		);

		dialog
			.showAndWait()
			.ifPresent(selection ->
				applySuggestion(selection, creating, existing)
			);
	}

	private void applySuggestion(
		ConflictResolutionSuggestion suggestion,
		boolean creating,
		Booking existing
	) {
		try {
			if (creating) {
				Booking created = schedulerSystem.createBooking(
					currentUser,
					suggestion.roomName(),
					suggestion.start(),
					suggestion.end()
				);
				setStatus(
					"Created booking " +
					bookingDisplayName(created) +
					" via assistant"
				);
			} else if (existing != null) {
				schedulerSystem.updateBooking(
					currentUser,
					existing.getId(),
					suggestion.start(),
					suggestion.end()
				);
				setStatus(
					"Updated booking " +
					bookingDisplayName(existing) +
					" via assistant"
				);
			}
			refreshBookings();
		} catch (IllegalStateException retryConflict) {
			showError("Unable to apply suggestion", retryConflict.getMessage());
		} catch (RuntimeException ex) {
			showError("Unable to apply suggestion", ex.getMessage());
		}
	}

	private void applyOverwrite(
		boolean creating,
		Booking existing,
		BookingForm requested
	) {
		try {
			if (creating) {
				Booking created = schedulerSystem.createBooking(
					currentUser,
					requested.room().getName(),
					requested.start(),
					requested.end()
				);
				setStatus(
					"Created booking " +
					bookingDisplayName(created) +
					" after overwriting"
				);
			} else if (existing != null) {
				schedulerSystem.updateBooking(
					currentUser,
					existing.getId(),
					requested.start(),
					requested.end()
				);
				setStatus(
					"Updated booking " +
					bookingDisplayName(existing) +
					" after overwriting"
				);
			}
			refreshBookings();
		} catch (RuntimeException ex) {
			showError("Unable to apply overwrite", ex.getMessage());
		}
	}

	private String formatSuggestion(ConflictResolutionSuggestion suggestion) {
		String window =
			suggestion.start().format(DATE_TIME_FORMAT) +
			" -> " +
			suggestion.end().format(DATE_TIME_FORMAT);
		return switch (suggestion.type()) {
			case ALTERNATE_ROOM -> suggestion.roomName() +
			" | " +
			window +
			" | " +
			suggestion.description();
			case ADJUST_TIME -> window + " | " + suggestion.description();
		};
	}

	private void showError(String title, String message) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(title);
		alert.setContentText(message);
		alert.showAndWait();
	}

	private record BookingForm(
		Room room,
		LocalDateTime start,
		LocalDateTime end
	) {}
}
