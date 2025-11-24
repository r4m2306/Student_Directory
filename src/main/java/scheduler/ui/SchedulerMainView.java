package scheduler.ui;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.Parent;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import scheduler.Role;
import scheduler.model.AttendanceSnapshot;
import scheduler.model.AuditLogEntry;
import scheduler.model.ClassSection;
import scheduler.model.ConflictResolutionSuggestion;
import scheduler.model.RecurrenceRule;
import scheduler.model.RecurrenceRule.WeekOfMonth;
import scheduler.model.RecurrenceRule.WeekdayInMonth;
import scheduler.model.Room;
import scheduler.model.RoomUsageSnapshot;
import scheduler.model.Schedule;
import scheduler.model.Schedule.AttendanceStatus;
import scheduler.model.Semester;
import scheduler.model.TimeSlot;
import scheduler.notification.NotificationMessage;
import scheduler.service.DashboardMetrics;
import scheduler.service.SchedulerSystem;
import scheduler.service.bulk.BulkCancellationResult;
import scheduler.service.bulk.BulkImportResult;
import scheduler.user.User;
import scheduler.util.Logger;

/**
 * Main application dashboard once a user is authenticated.
 */
public final class SchedulerMainView {

	private static final Logger LOG = Logger.forClass(SchedulerMainView.class);

	private static final DateTimeFormatter DATE_TIME_FORMAT =
		DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	private static final DateTimeFormatter TIME_FORMAT =
		DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
		DateTimeFormatter.ofPattern("EEE, MMM d yyyy");
	private static final double SIDEBAR_WIDTH = 220.0;

	private enum ViewSection {
		OVERVIEW,
		ROOMS,
		SCHEDULES,
		ACADEMICS,
		TIMETABLE,
		USERS,
		NOTIFICATIONS,
	}

	private final SchedulerSystem schedulerSystem;
	private final Stage primaryStage;
	private final User currentUser;
	private final Runnable onLogout;
	private final BorderPane root;
	private final Map<ViewSection, Parent> viewCache = new EnumMap<>(
		ViewSection.class
	);
	private final Map<ViewSection, Button> navButtons = new EnumMap<>(
		ViewSection.class
	);
	private StackPane contentContainer;
	private ContextMenu profileMenu;

	private TableView<Room> roomTable;
	private TableView<Schedule> scheduleTable;
	private TableView<User> userTable;
	private TableView<AuditLogEntry> scheduleAuditTable;
	private TableView<AuditLogEntry> userAuditTable;
	private ListView<NotificationMessage> notificationList;
	private TableView<AttendanceSnapshot> attendeeTable;
	private TableView<RoomUsageSnapshot> usageTable;
	private TableView<RoomUsageSnapshot.ScheduleSlice> usageDetailTable;
	private ListView<String> usageAlertList;
	private TableView<Semester> semesterTable;
	private TableView<ClassSection> classSectionTable;
	private TableView<String> sectionRosterTable;

	private final ObservableList<Room> roomItems =
		FXCollections.observableArrayList();
	private final ObservableList<Schedule> scheduleItems =
		FXCollections.observableArrayList();
	private final ObservableList<User> userItems =
		FXCollections.observableArrayList();
	private final ObservableList<AuditLogEntry> scheduleAuditItems =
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
		RoomUsageSnapshot.ScheduleSlice
	> usageDetailItems = FXCollections.observableArrayList();
	private final ObservableList<String> usageAlertItems =
		FXCollections.observableArrayList();
	private final ObservableList<Schedule> dashboardUpcomingItems =
		FXCollections.observableArrayList();
	private final ObservableList<
		DashboardMetrics.PendingApproval
	> dashboardPendingItems = FXCollections.observableArrayList();
	private final ObservableList<Semester> semesterItems =
		FXCollections.observableArrayList();
	private final ObservableList<ClassSection> classSectionItems =
		FXCollections.observableArrayList();
	private final ObservableList<String> sectionRosterItems =
		FXCollections.observableArrayList();

	private Label statusLabel;
	private Label scheduleAuditPlaceholder;
	private Label userAuditPlaceholder;
	private Label notificationPlaceholder;
	private Label attendeePlaceholder;
	private Label usageSummaryLabel;
	private Label usageDetailPlaceholder;
	private Label usageAlertPlaceholder;
	private Label semesterPlaceholder;
	private Label classSectionPlaceholder;
	private Label sectionRosterPlaceholder;
	private Label classSectionDetailsLabel;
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
	private Label dashboardTodaySchedulesLabel;
	private Label dashboardTodayCreatedLabel;
	private Label dashboardCapacityLabel;
	private Label dashboardUtilizationDetailLabel;
	private Label dashboardSectionTotalLabel;
	private Label dashboardSectionActiveLabel;
	private Label dashboardSectionDraftLabel;
	private Label dashboardSectionArchivedLabel;
	private ListView<Schedule> dashboardUpcomingList;
	private ListView<DashboardMetrics.PendingApproval> dashboardPendingList;
	private Label dashboardUpcomingPlaceholder;
	private Label dashboardPendingPlaceholder;
	private PieChart utilizationPieChart;
	private PieChart.Data dashboardBookedSlice;
	private PieChart.Data dashboardIdleSlice;
	private UUID classSectionFilterSemesterId;

	public SchedulerMainView(
		SchedulerSystem schedulerSystem,
		Stage primaryStage,
		User currentUser,
		Runnable onLogout
	) {
		this.schedulerSystem = schedulerSystem;
		this.primaryStage = primaryStage;
		this.currentUser = currentUser;
		this.onLogout = onLogout;
		this.root = buildRoot();
		refreshRooms();
		refreshSchedules();
		refreshUsers();
		refreshNotifications();
	}

	public Parent getRoot() {
		return root;
	}

	public void setStatus(String message) {
		if (statusLabel != null) {
			statusLabel.setText(message);
		}
	}

	private BorderPane buildRoot() {
		BorderPane container = new BorderPane();
		container.setPadding(new Insets(0));
		container.setStyle(UIStyles.APP_BACKGROUND_STYLE);

		profileMenu = createProfileMenu();
		contentContainer = new StackPane();
		contentContainer.setStyle("-fx-background-color: transparent;");
		contentContainer.setPadding(new Insets(24));

		container.setLeft(buildSidebar());
		container.setCenter(contentContainer);

		statusLabel = new Label("Ready");
		statusLabel.setPadding(new Insets(12, 24, 12, 24));
		statusLabel.setStyle(
			"-fx-text-fill: " + UIStyles.COLOR_NAVY + "; -fx-background-color: rgba(255,255,255,0.85); -fx-font-size: 12px; -fx-border-radius: 0 0 12px 12px; -fx-background-radius: 0 0 12px 12px; -fx-effect: dropshadow(gaussian, rgba(15,23,42,0.12), 16, 0, 0, -2);"
		);
		statusLabel.setMaxWidth(Double.MAX_VALUE);
		statusLabel.setAlignment(Pos.CENTER_LEFT);
		container.setBottom(statusLabel);

		showSection(ViewSection.OVERVIEW);
		return container;
	}

	private VBox buildSidebar() {
		VBox sidebar = new VBox();
		sidebar.setPrefWidth(SIDEBAR_WIDTH);
		sidebar.setMinWidth(SIDEBAR_WIDTH);
		sidebar.setMaxWidth(SIDEBAR_WIDTH);
		sidebar.setPadding(new Insets(24, 24, 24, 24));
		sidebar.setSpacing(24);
		sidebar.setStyle(
			"-fx-background-color: " + UIStyles.COLOR_PRIMARY + ";"
		);

		HBox logoRow = new HBox();
		logoRow.setAlignment(Pos.TOP_LEFT);
		logoRow.setPadding(new Insets(0, 0, 12, 0));
		ImageView logoView = createLogoView();
		if (logoView != null) {
			logoRow.getChildren().add(logoView);
		}

		VBox navContainer = new VBox();
		navContainer.setSpacing(4);
		navContainer.setFillWidth(true);
		navContainer.setPadding(new Insets(12, 0, 12, 0));
		navContainer
			.getChildren()
			.add(createNavButton("Overview", ViewSection.OVERVIEW));
		navContainer
			.getChildren()
			.add(createNavButton("Rooms", ViewSection.ROOMS));
		navContainer
			.getChildren()
			.add(createNavButton("Schedules", ViewSection.SCHEDULES));
		navContainer
			.getChildren()
			.add(createNavButton("Academics", ViewSection.ACADEMICS));
		navContainer
			.getChildren()
			.add(createNavButton("Timetable", ViewSection.TIMETABLE));
		if (currentUser.getRole().canManageUsers()) {
			navContainer
				.getChildren()
				.add(createNavButton("Users", ViewSection.USERS));
		}
		navContainer
			.getChildren()
			.add(createNavButton("Notifications", ViewSection.NOTIFICATIONS));

		Region spacer = new Region();
		VBox.setVgrow(spacer, Priority.ALWAYS);

		HBox profileSection = buildProfileSection();

		sidebar
			.getChildren()
			.addAll(logoRow, navContainer, spacer, profileSection);
		return sidebar;
	}

	private Button createNavButton(String label, ViewSection section) {
		Button button = new Button(label);
		button.setAlignment(Pos.CENTER_LEFT);
		button.setMaxWidth(Double.MAX_VALUE);
		UIStyles.styleNavButton(button, false);
		button.setCursor(Cursor.HAND);
		button.setFocusTraversable(false);
		button.setOnAction(event -> showSection(section));
		navButtons.put(section, button);
		return button;
	}

	private HBox buildProfileSection() {
		HBox container = new HBox(12);
		container.setAlignment(Pos.CENTER_LEFT);
		container.setStyle(
			"-fx-padding: 16 12; -fx-background-color: transparent;"
		);
		ImageView avatarView = loadImage("/images/user.png", 36);
		if (avatarView == null) {
			Region placeholder = new Region();
			placeholder.setPrefSize(36, 36);
			placeholder.setStyle(
				"-fx-background-color: " + UIStyles.COLOR_PRIMARY_HOVER + ";"
			);
			container.getChildren().add(placeholder);
		} else {
			avatarView.setFitHeight(36);
			avatarView.setFitWidth(36);
			container.getChildren().add(avatarView);
		}

		Label usernameLabel = new Label(currentUser.getUsername());
		usernameLabel.setStyle(
			"-fx-text-fill: " +
			UIStyles.COLOR_ON_PRIMARY +
			"; -fx-font-size: 13px; -fx-font-weight: bold;"
		);
		container.getChildren().add(usernameLabel);
		container.setCursor(Cursor.HAND);
		container.setOnMouseClicked(event -> {
			if (
				event.getButton() == MouseButton.PRIMARY && profileMenu != null
			) {
				profileMenu.show(
					container,
					event.getScreenX(),
					event.getScreenY()
				);
			}
		});
		return container;
	}

	private ImageView createLogoView() {
		ImageView logoView = loadImage("/images/logo-light.png", 48);
		if (logoView != null) {
			logoView.setPreserveRatio(true);
		}
		return logoView;
	}

	private ImageView loadImage(String resourcePath, double targetWidth) {
		URL url = getClass().getResource(resourcePath);
		if (url == null) {
			LOG.debug("Resource missing: %s", resourcePath);
			return null;
		}
		Image image = new Image(
			url.toExternalForm(),
			targetWidth,
			0,
			true,
			true
		);
		ImageView view = new ImageView(image);
		view.setFitWidth(targetWidth);
		view.setPreserveRatio(true);
		view.setSmooth(true);
		return view;
	}

	private ContextMenu createProfileMenu() {
		ContextMenu menu = new ContextMenu();
		MenuItem logoutItem = new MenuItem("Logout");
		logoutItem.setOnAction(event -> onLogout.run());
		MenuItem exitItem = new MenuItem("Exit");
		exitItem.setOnAction(event -> Platform.exit());
		menu.getItems().addAll(logoutItem, exitItem);
		return menu;
	}

	private void showSection(ViewSection section) {
		if (section == null) {
			return;
		}
		Parent content = viewCache.get(section);
		if (content == null) {
			content = switch (section) {
				case OVERVIEW -> buildDashboardView();
				case ROOMS -> buildRoomsView();
				case SCHEDULES -> buildSchedulesView();
				case ACADEMICS -> buildAcademicsView();
				case TIMETABLE -> buildUsageView();
				case USERS -> buildUsersView();
				case NOTIFICATIONS -> buildNotificationsView();
			};
			if (content != null) {
				viewCache.put(section, content);
			}
		}
		if (content == null) {
			return;
		}
		contentContainer.getChildren().setAll(content);
		updateNavSelection(section);
		switch (section) {
			case OVERVIEW -> refreshDashboardMetrics();
			case ROOMS -> refreshRooms();
			case SCHEDULES -> refreshSchedules();
			case ACADEMICS -> refreshSemesters();
			case TIMETABLE -> rerunUsageAnalysis();
			case USERS -> refreshUsers();
			case NOTIFICATIONS -> refreshNotifications();
		}
	}

	private void updateNavSelection(ViewSection section) {
		navButtons.forEach((view, button) -> {
			if (button == null) {
				return;
			}
			UIStyles.setNavButtonActive(button, view == section);
		});
	}

	private Parent buildDashboardView() {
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
		dashboardTodaySchedulesLabel = createMetricValueLabel();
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
					"Upcoming Schedules",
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
							dashboardTodaySchedulesLabel,
							"Schedules happening today"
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
				statRow.getChildren().add(createSectionStatsCard());
			}
			case TEACHER -> {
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
							dashboardTodaySchedulesLabel,
							"Schedules happening today"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Schedules created today",
							dashboardTodayCreatedLabel,
							"New Schedules logged"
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
				statRow.getChildren().add(createSectionStatsCard());
			}
			case STUDENT -> {
				// Students keep the base cards only.
			}
		}
		root.getChildren().add(statRow);

		HBox contentRow = new HBox(16);
		contentRow.setAlignment(javafx.geometry.Pos.TOP_LEFT);

		VBox upcomingCard = createContentCard("Upcoming schedules");
		dashboardUpcomingPlaceholder = createDashboardPlaceholder(
			"No upcoming schedules in the next 7 days."
		);
		dashboardUpcomingList = new ListView<>(dashboardUpcomingItems);
		dashboardUpcomingList.setPlaceholder(dashboardUpcomingPlaceholder);
		configureDashboardListView(dashboardUpcomingList);
		dashboardUpcomingList.setCellFactory(list ->
			new ListCell<>() {
				@Override
				protected void updateItem(Schedule item, boolean empty) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						return;
					}
					StringBuilder builder = new StringBuilder();
					builder.append(scheduleDisplayName(item));
					builder.append(System.lineSeparator());
					builder
						.append(item.getRoom().getName())
						.append(" - Owner: ")
						.append(item.getScheduledBy());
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

		ScrollPane scroller = UIStyles.wrapInScroll(root);
		applyPieChartMonochromeStyle(utilizationPieChart);
		refreshDashboardMetrics();
		return scroller;
	}

	private Parent buildRoomsView() {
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
		UIStyles.styleSecondaryButton(refresh);

		Button add = new Button("Add Room");
		add.setOnAction(event -> showRoomDialog(null));
		UIStyles.stylePrimaryButton(add);

		Button edit = new Button("Edit Room");
		edit.setOnAction(event -> {
			UIStyles.styleSecondaryButton(edit);
			Room selected = roomTable.getSelectionModel().getSelectedItem();
			if (selected != null) {
				showRoomDialog(selected);
			}
		});

		Button delete = new Button("Delete Room");
		delete.setOnAction(event -> {
			UIStyles.styleSecondaryButton(delete);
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

		roomTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		HBox actionRow = UIStyles.createActionRow(refresh, add, edit, delete);
		HBox.setHgrow(actionRow, Priority.NEVER);

		VBox roomsCard = UIStyles.createCard("Rooms", roomTable, actionRow);
		VBox.setVgrow(roomTable, Priority.ALWAYS);

		VBox content = UIStyles.createPageContainer(roomsCard);

		ScrollPane scroller = UIStyles.wrapInScroll(content);
		return scroller;
	}

	private Parent buildSchedulesView() {
		scheduleTable = new TableView<>();
		scheduleTable.setItems(scheduleItems);
		scheduleTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		scheduleTable
			.getSelectionModel()
			.setSelectionMode(SelectionMode.MULTIPLE);

		TableColumn<Schedule, String> scheduleCol = new TableColumn<>(
			"Schedule"
		);
		scheduleCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				scheduleDisplayName(data.getValue())
			)
		);
		scheduleCol.setSortable(false);

		TableColumn<Schedule, String> roomCol = new TableColumn<>("Room");
		roomCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getRoom().getName()
			)
		);

		TableColumn<Schedule, String> startCol = new TableColumn<>("Start");
		startCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				scheduleStart(data.getValue()).format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<Schedule, String> endCol = new TableColumn<>("End");
		endCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				scheduleEnd(data.getValue()).format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<Schedule, String> ownerCol = new TableColumn<>("Booked By");
		ownerCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getBookedBy()
			)
		);

		scheduleTable
			.getColumns()
			.setAll(List.of(scheduleCol, roomCol, startCol, endCol, ownerCol));
		scheduleTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				loadScheduleAudit(newSelection);
				loadAttendees(newSelection);
			});
		scheduleTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Schedule>) change -> updateBulkActions()
			);
		scheduleTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		attendeeTable = new TableView<>();
		attendeeTable.setItems(attendeeItems);
		attendeeTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		attendeePlaceholder = new Label("Select a Schedule to view attendees.");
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

		Button refreshAttendeesButton = new Button("Refresh Attendees");
		refreshAttendeesButton.setOnAction(event ->
			loadAttendees(scheduleTable.getSelectionModel().getSelectedItem())
		);
		UIStyles.styleSecondaryButton(refreshAttendeesButton);

		inviteAttendeesButton = new Button("Invite Attendees");
		inviteAttendeesButton.setOnAction(event -> {
			UIStyles.stylePrimaryButton(inviteAttendeesButton);
			Schedule selected = scheduleTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showInviteDialog(selected);
			}
		});

		acceptInviteButton = new Button("RSVP Accept");
		UIStyles.styleSecondaryButton(acceptInviteButton);
		acceptInviteButton.setOnAction(event -> {
			Schedule selected = scheduleTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				respondToInvitation(selected, AttendanceStatus.ACCEPTED);
			}
		});

		declineInviteButton = new Button("RSVP Decline");
		UIStyles.styleSecondaryButton(declineInviteButton);
		declineInviteButton.setOnAction(event -> {
			Schedule selected = scheduleTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				respondToInvitation(selected, AttendanceStatus.DECLINED);
			}
		});

		remindAttendeesButton = new Button("Send Reminder");
		UIStyles.styleSecondaryButton(remindAttendeesButton);
		remindAttendeesButton.setOnAction(event -> {
			Schedule selected = scheduleTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showReminderDialog(selected);
			}
		});

		HBox attendeeActions = UIStyles.createActionRow(
			refreshAttendeesButton,
			inviteAttendeesButton,
			acceptInviteButton,
			declineInviteButton,
			remindAttendeesButton
		);
		updateAttendeeButtons(null);

		scheduleAuditTable = new TableView<>();
		scheduleAuditTable.setItems(scheduleAuditItems);
		scheduleAuditTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		scheduleAuditPlaceholder = new Label(
			"Select a Schedule to view history."
		);
		scheduleAuditTable.setPlaceholder(scheduleAuditPlaceholder);
		scheduleAuditTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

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

		scheduleAuditTable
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
		scheduleAuditTable.setPrefHeight(180);

		Button refresh = new Button("Refresh");
		refresh.setOnAction(event -> refreshSchedules());
		UIStyles.styleSecondaryButton(refresh);

		Button add = new Button("Create Schedule");
		add.setOnAction(event -> showScheduleDialog(null));
		UIStyles.stylePrimaryButton(add);

		Button edit = new Button("Update Schedule");
		UIStyles.styleSecondaryButton(edit);
		edit.setOnAction(event -> {
			Schedule selected = scheduleTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showScheduleDialog(selected);
			}
		});

		Button delete = new Button("Cancel Schedule");
		UIStyles.styleSecondaryButton(delete);
		delete.setOnAction(event -> {
			Schedule selected = scheduleTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				confirmDeleteSchedule(selected);
			}
		});

		bulkCancelButton = new Button("Cancel Selected");
		bulkCancelButton.setOnAction(event -> handleBulkCancelSchedules());
		bulkCancelButton.setDisable(true);
		UIStyles.styleSecondaryButton(bulkCancelButton);

		Button exportCsv = new Button("Export CSV");
		exportCsv.setOnAction(event -> handleExport(".csv", "CSV Files (*.csv)")
		);
		UIStyles.styleSecondaryButton(exportCsv);

		Button exportXlsx = new Button("Export Excel");
		exportXlsx.setOnAction(event ->
			handleExport(".xlsx", "Excel Files (*.xlsx)")
		);
		UIStyles.styleSecondaryButton(exportXlsx);

		Button importButton = new Button("Import Schedules");
		importButton.setOnAction(event -> handleImport());
		boolean canManageBookings = currentUser
			.getRole()
			.canManageAllBookings();
		importButton.setDisable(!canManageBookings);
		UIStyles.styleSecondaryButton(importButton);

		boolean canCreate = canManageBookings;
		add.setDisable(!canCreate);

		boolean canModify = canManageBookings;
		if (canModify) {
			edit
				.disableProperty()
				.bind(
					scheduleTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
			delete
				.disableProperty()
				.bind(
					scheduleTable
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
			.bind(Bindings.isEmpty(scheduleTable.getItems()));
		exportXlsx
			.disableProperty()
			.bind(Bindings.isEmpty(scheduleTable.getItems()));

		HBox ScheduleActions = UIStyles.createActionRow(
			refresh,
			add,
			edit,
			delete,
			bulkCancelButton,
			exportCsv,
			exportXlsx,
			importButton
		);

		VBox SchedulesCard = UIStyles.createCard(
			"Schedules",
			scheduleTable,
			ScheduleActions
		);
		VBox.setVgrow(scheduleTable, Priority.ALWAYS);

		VBox attendeesCard = UIStyles.createCard(
			"Attendees",
			attendeeTable,
			attendeeActions
		);
		VBox.setVgrow(attendeeTable, Priority.ALWAYS);
		VBox auditCard = UIStyles.createCard(
			"Audit History",
			scheduleAuditTable
		);
		VBox.setVgrow(scheduleAuditTable, Priority.ALWAYS);

		VBox content = UIStyles.createPageContainer(
			SchedulesCard,
			attendeesCard,
			auditCard
		);

		ScrollPane scroller = UIStyles.wrapInScroll(content);
		updateBulkActions();
		return scroller;
	}

	private Parent buildAcademicsView() {
		boolean canManage = currentUser.getRole().canManageRooms();
		semesterTable = new TableView<>();
		semesterTable.setItems(semesterItems);
		semesterTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		TableColumn<Semester, String> semesterCodeCol = new TableColumn<>(
			"Code"
		);
		semesterCodeCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getCode()
			)
		);
		TableColumn<Semester, String> semesterNameCol = new TableColumn<>(
			"Name"
		);
		semesterNameCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getName()
			)
		);
		TableColumn<Semester, String> semesterWindowCol = new TableColumn<>(
			"Window"
		);
		semesterWindowCol.setCellValueFactory(data -> {
			Semester semester = data.getValue();
			String text =
				semester.getStartDate().format(DISPLAY_DATE_FORMAT) +
				" -> " +
				semester.getEndDate().format(DISPLAY_DATE_FORMAT);
			return new javafx.beans.property.SimpleStringProperty(text);
		});
		TableColumn<Semester, String> semesterStatusCol = new TableColumn<>(
			"Status"
		);
		semesterStatusCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getStatus().name()
			)
		);
		semesterTable
			.getColumns()
			.setAll(
				List.of(
					semesterCodeCol,
					semesterNameCol,
					semesterWindowCol,
					semesterStatusCol
				)
			);
		semesterTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);
		semesterPlaceholder = new Label("No semesters defined yet.");
		semesterTable.setPlaceholder(semesterPlaceholder);
		semesterTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				classSectionFilterSemesterId = newSelection == null
					? null
					: newSelection.getId();
				refreshClassSections();
			});

		Button refreshSemestersButton = new Button("Refresh");
		refreshSemestersButton.setOnAction(event -> refreshSemesters());
		UIStyles.styleSecondaryButton(refreshSemestersButton);
		Button addSemesterButton = new Button("Add Semester");
		addSemesterButton.setOnAction(event -> showSemesterDialog(null));
		UIStyles.stylePrimaryButton(addSemesterButton);
		Button editSemesterButton = new Button("Edit Semester");
		editSemesterButton.setOnAction(event -> {
			Semester selected = semesterTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showSemesterDialog(selected);
			}
		});
		UIStyles.styleSecondaryButton(editSemesterButton);
		Button deleteSemesterButton = new Button("Delete Semester");
		deleteSemesterButton.setOnAction(event -> {
			Semester selected = semesterTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				confirmDeleteSemester(selected);
			}
		});
		UIStyles.styleSecondaryButton(deleteSemesterButton);
		addSemesterButton.setDisable(!canManage);
		if (canManage) {
			editSemesterButton
				.disableProperty()
				.bind(
					semesterTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
			deleteSemesterButton
				.disableProperty()
				.bind(
					semesterTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
		} else {
			editSemesterButton.setDisable(true);
			deleteSemesterButton.setDisable(true);
		}
		HBox semesterActions = UIStyles.createActionRow(
			refreshSemestersButton,
			addSemesterButton,
			editSemesterButton,
			deleteSemesterButton
		);
		VBox.setVgrow(semesterTable, Priority.ALWAYS);
		VBox semestersCard = UIStyles.createCard(
			"Semesters",
			semesterTable,
			semesterActions
		);

		classSectionTable = new TableView<>();
		classSectionTable.setItems(classSectionItems);
		classSectionTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		TableColumn<ClassSection, String> sectionNameCol = new TableColumn<>(
			"Name"
		);
		sectionNameCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getName()
			)
		);
		TableColumn<ClassSection, String> sectionAdviserCol = new TableColumn<>(
			"Adviser"
		);
		sectionAdviserCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getAdviserUsername()
			)
		);
		TableColumn<ClassSection, String> sectionSemesterCol =
			new TableColumn<>("Semester");
		sectionSemesterCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				resolveSemesterName(data.getValue().getSemesterId())
			)
		);
		TableColumn<ClassSection, Integer> sectionStudentCountCol =
			new TableColumn<>("Students");
		sectionStudentCountCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleIntegerProperty(
				data.getValue().studentCount()
			).asObject()
		);
		classSectionTable
			.getColumns()
			.setAll(
				List.of(
					sectionNameCol,
					sectionAdviserCol,
					sectionSemesterCol,
					sectionStudentCountCol
				)
			);
		classSectionTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);
		classSectionPlaceholder = new Label("No class sections yet.");
		classSectionTable.setPlaceholder(classSectionPlaceholder);
		classSectionTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) ->
				populateSectionDetails(newSelection)
			);
		classSectionDetailsLabel = new Label(
			"Select a class section to view roster details."
		);
		classSectionDetailsLabel.setWrapText(true);
		Button refreshSectionsButton = new Button("Refresh");
		refreshSectionsButton.setOnAction(event -> refreshClassSections());
		UIStyles.styleSecondaryButton(refreshSectionsButton);
		Button addSectionButton = new Button("Add Section");
		addSectionButton.setOnAction(event -> showClassSectionDialog(null));
		UIStyles.stylePrimaryButton(addSectionButton);
		Button editSectionButton = new Button("Edit Section");
		editSectionButton.setOnAction(event -> {
			ClassSection selected = classSectionTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showClassSectionDialog(selected);
			}
		});
		UIStyles.styleSecondaryButton(editSectionButton);
		Button deleteSectionButton = new Button("Delete Section");
		deleteSectionButton.setOnAction(event -> {
			ClassSection selected = classSectionTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				confirmDeleteClassSection(selected);
			}
		});
		UIStyles.styleSecondaryButton(deleteSectionButton);
		addSectionButton.setDisable(!canManage);
		if (canManage) {
			editSectionButton
				.disableProperty()
				.bind(
					classSectionTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
			deleteSectionButton
				.disableProperty()
				.bind(
					classSectionTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
		} else {
			editSectionButton.setDisable(true);
			deleteSectionButton.setDisable(true);
		}
		HBox sectionActions = UIStyles.createActionRow(
			refreshSectionsButton,
			addSectionButton,
			editSectionButton,
			deleteSectionButton
		);
		VBox.setVgrow(classSectionTable, Priority.ALWAYS);
		VBox sectionsCard = UIStyles.createCard(
			"Class Sections",
			classSectionTable,
			classSectionDetailsLabel,
			sectionActions
		);

		sectionRosterTable = new TableView<>();
		sectionRosterTable.setItems(sectionRosterItems);
		sectionRosterTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		TableColumn<String, String> rosterUsernameCol = new TableColumn<>(
			"Student"
		);
		rosterUsernameCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(data.getValue())
		);
		sectionRosterTable.getColumns().setAll(List.of(rosterUsernameCol));
		sectionRosterTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);
		sectionRosterPlaceholder = new Label(
			"Select a class section to view the roster."
		);
		sectionRosterTable.setPlaceholder(sectionRosterPlaceholder);
		Button refreshRosterButton = new Button("Refresh Roster");
		refreshRosterButton.setOnAction(event -> refreshClassSections());
		UIStyles.styleSecondaryButton(refreshRosterButton);
		Button enrollStudentButton = new Button("Enroll Student");
		enrollStudentButton.setOnAction(event -> {
			ClassSection selected = classSectionTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showEnrollStudentDialog(selected);
			}
		});
		UIStyles.stylePrimaryButton(enrollStudentButton);
		Button dropStudentButton = new Button("Remove Student");
		dropStudentButton.setOnAction(event -> handleRemoveSelectedStudent());
		UIStyles.styleSecondaryButton(dropStudentButton);
		Button joinSectionButton = new Button("Join Myself");
		joinSectionButton.setOnAction(event -> handleSelfEnrollment());
		UIStyles.styleSecondaryButton(joinSectionButton);
		Button leaveSectionButton = new Button("Leave Section");
		leaveSectionButton.setOnAction(event -> handleSelfRemoval());
		UIStyles.styleSecondaryButton(leaveSectionButton);
		boolean canModifyRoster = currentUser.getRole().canManageRooms();
		enrollStudentButton.setDisable(!canModifyRoster);
		if (!canModifyRoster) {
			dropStudentButton.setDisable(true);
		} else {
			dropStudentButton
				.disableProperty()
				.bind(
					sectionRosterTable
						.getSelectionModel()
						.selectedItemProperty()
						.isNull()
				);
		}
		HBox enrollmentActions = UIStyles.createActionRow(
			refreshRosterButton,
			enrollStudentButton,
			dropStudentButton,
			joinSectionButton,
			leaveSectionButton
		);
		VBox.setVgrow(sectionRosterTable, Priority.ALWAYS);
		VBox enrollmentsCard = UIStyles.createCard(
			"Roster",
			sectionRosterTable,
			enrollmentActions
		);

		VBox content = UIStyles.createPageContainer(
			semestersCard,
			sectionsCard,
			enrollmentsCard
		);
		ScrollPane scroller = UIStyles.wrapInScroll(content);
		return scroller;
	}

	private Parent buildUsageView() {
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

		TableColumn<RoomUsageSnapshot, Integer> scheduleCountCol =
			new TableColumn<>("Schedules");
		scheduleCountCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleIntegerProperty(
				data.getValue().scheduleCount()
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
				data.getValue().maxConcurrentSchedules()
			).asObject()
		);

		usageTable
			.getColumns()
			.setAll(
				List.of(
					roomCol,
					capacityCol,
					scheduleCountCol,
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
		usageTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		usageDetailTable = new TableView<>();
		usageDetailTable.setItems(usageDetailItems);
		usageDetailTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		usageDetailPlaceholder = new Label(
			"Select a room to inspect schedules."
		);
		usageDetailTable.setPlaceholder(usageDetailPlaceholder);
		usageDetailTable.setPrefHeight(180);
		usageDetailTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		TableColumn<RoomUsageSnapshot.ScheduleSlice, String> detailIdCol =
			new TableColumn<>("Schedule");
		detailIdCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				scheduleDisplayName(data.getValue().schedule())
			)
		);
		detailIdCol.setSortable(false);

		TableColumn<RoomUsageSnapshot.ScheduleSlice, String> detailWindowCol =
			new TableColumn<>("Window");
		detailWindowCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().sliceStart().format(DATE_TIME_FORMAT) +
				" -> " +
				data.getValue().sliceEnd().format(DATE_TIME_FORMAT)
			)
		);

		TableColumn<RoomUsageSnapshot.ScheduleSlice, String> detailOwnerCol =
			new TableColumn<>("Scheduled By");
		detailOwnerCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().schedule().getScheduledBy()
			)
		);

		TableColumn<RoomUsageSnapshot.ScheduleSlice, String> detailStatusCol =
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
		usageAlertList.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		DatePicker startPicker = new DatePicker(LocalDate.now());
		DatePicker endPicker = new DatePicker(LocalDate.now());
		TextField startTimeField = new TextField("08:00");
		TextField endTimeField = new TextField("18:00");
		Button analyzeButton = new Button("Analyze");
		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");
		UIStyles.stylePrimaryButton(analyzeButton);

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

		VBox controlsCard = UIStyles.createCard(
			"Analysis",
			controls,
			errorLabel,
			usageSummaryLabel
		);
		VBox usageCard = UIStyles.createCard("Usage Overview", usageTable);
		VBox.setVgrow(usageTable, Priority.ALWAYS);
		VBox.setVgrow(usageCard, Priority.ALWAYS);
		VBox detailCard = UIStyles.createCard(
			"Room Timeline",
			usageDetailTable
		);
		VBox alertCard = UIStyles.createCard("Alerts", usageAlertList);

		VBox content = UIStyles.createPageContainer(
			controlsCard,
			usageCard,
			detailCard,
			alertCard
		);

		ScrollPane scroller = UIStyles.wrapInScroll(content);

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

		return scroller;
	}

	private Parent buildUsersView() {
		boolean canView = currentUser.getRole().canManageUsers();
		if (!canView) {
			return null;
		}

		userTable = new TableView<>();
		userTable.setItems(userItems);
		userTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		userTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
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
		userAuditTable.setPrefHeight(180);
		userAuditTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		Button refresh = new Button("Refresh");
		refresh.setOnAction(event -> refreshUsers());
		UIStyles.styleSecondaryButton(refresh);

		Button add = new Button("Create User");
		add.setOnAction(event -> showUserDialog());
		UIStyles.stylePrimaryButton(add);

		Button changeRole = new Button("Change Role");
		changeRole.setOnAction(event -> {
			UIStyles.styleSecondaryButton(changeRole);
			User selected = userTable.getSelectionModel().getSelectedItem();
			if (selected != null) {
				showRoleChangeDialog(selected);
			}
		});

		Button delete = new Button("Delete User");
		delete.setOnAction(event -> {
			UIStyles.styleSecondaryButton(delete);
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

		HBox actionRow = UIStyles.createActionRow(
			refresh,
			add,
			changeRole,
			delete
		);

		VBox usersCard = UIStyles.createCard("Users", userTable, actionRow);
		VBox.setVgrow(userTable, Priority.ALWAYS);
		VBox auditCard = UIStyles.createCard("Audit History", userAuditTable);
		VBox.setVgrow(userAuditTable, Priority.ALWAYS);

		VBox content = UIStyles.createPageContainer(usersCard, auditCard);

		ScrollPane scroller = UIStyles.wrapInScroll(content);
		return scroller;
	}

	private Parent buildNotificationsView() {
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
		notificationList.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		Button refreshButton = new Button("Refresh");
		refreshButton.setOnAction(event -> refreshNotifications());
		UIStyles.styleSecondaryButton(refreshButton);

		Button markAllRead = new Button("Mark All Read");
		markAllRead.setOnAction(event -> {
			UIStyles.styleSecondaryButton(markAllRead);
			if (currentUser != null) {
				schedulerSystem.clearNotifications(currentUser);
				refreshNotifications();
			}
		});

		HBox toolbar = UIStyles.createActionRow(refreshButton, markAllRead);

		VBox notificationsCard = UIStyles.createCard(
			"Notifications",
			notificationList,
			toolbar
		);
		VBox.setVgrow(notificationList, Priority.ALWAYS);

		VBox content = UIStyles.createPageContainer(notificationsCard);

		ScrollPane scroller = UIStyles.wrapInScroll(content);
		return scroller;
	}

	private void refreshRooms() {
		roomItems.setAll(schedulerSystem.listRooms());
	}

	private void refreshSchedules() {
		scheduleItems.setAll(schedulerSystem.listSchedules(currentUser));
		if (scheduleTable != null) {
			Schedule selected = scheduleTable
				.getSelectionModel()
				.getSelectedItem();
			loadScheduleAudit(selected);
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

	private void refreshSemesters() {
		if (schedulerSystem == null || currentUser == null) {
			return;
		}
		try {
			List<Semester> semesters = schedulerSystem.listSemesters(
				currentUser
			);
			UUID desiredSelection = classSectionFilterSemesterId;
			if (semesterTable != null) {
				Semester currentSelection = semesterTable
					.getSelectionModel()
					.getSelectedItem();
				if (currentSelection != null) {
					desiredSelection = currentSelection.getId();
				}
			}
			semesterItems.setAll(semesters);
			if (semesterTable != null) {
				if (semesters.isEmpty()) {
					semesterTable.getSelectionModel().clearSelection();
					classSectionFilterSemesterId = null;
					if (semesterPlaceholder != null) {
						semesterPlaceholder.setText(
							"No semesters defined yet."
						);
					}
				} else {
					Semester toSelect = null;
					if (desiredSelection != null) {
						for (Semester semester : semesters) {
							if (semester.getId().equals(desiredSelection)) {
								toSelect = semester;
								break;
							}
						}
					}
					if (toSelect == null) {
						toSelect = semesters.get(0);
					}
					semesterTable.getSelectionModel().select(toSelect);
					semesterTable.scrollTo(toSelect);
					classSectionFilterSemesterId = toSelect.getId();
				}
			} else if (
				classSectionFilterSemesterId == null && !semesters.isEmpty()
			) {
				classSectionFilterSemesterId = semesters.get(0).getId();
			}
		} catch (RuntimeException ex) {
			LOG.debug("Unable to load semesters: %s", ex.getMessage());
			if (semesterPlaceholder != null) {
				semesterPlaceholder.setText("Unable to load semesters.");
			}
		}
		refreshClassSections();
	}

	private void refreshClassSections() {
		if (schedulerSystem == null || currentUser == null) {
			return;
		}
		UUID filterId = classSectionFilterSemesterId;
		try {
			List<ClassSection> sections = schedulerSystem.listClassSections(
				currentUser,
				filterId
			);
			UUID desiredSectionId = null;
			if (classSectionTable != null) {
				ClassSection selected = classSectionTable
					.getSelectionModel()
					.getSelectedItem();
				if (selected != null) {
					desiredSectionId = selected.getId();
				}
			}
			classSectionItems.setAll(sections);
			if (classSectionTable != null) {
				if (sections.isEmpty()) {
					classSectionTable.getSelectionModel().clearSelection();
					if (classSectionPlaceholder != null) {
						classSectionPlaceholder.setText(
							filterId == null
								? "No class sections yet."
								: "No class sections for the selected semester."
						);
					}
				} else {
					ClassSection toSelect = null;
					if (desiredSectionId != null) {
						for (ClassSection section : sections) {
							if (section.getId().equals(desiredSectionId)) {
								toSelect = section;
								break;
							}
						}
					}
					if (toSelect == null) {
						toSelect = sections.get(0);
					}
					classSectionTable.getSelectionModel().select(toSelect);
					classSectionTable.scrollTo(toSelect);
				}
			}
			ClassSection active = classSectionTable == null
				? null
				: classSectionTable.getSelectionModel().getSelectedItem();
			populateSectionDetails(active);
		} catch (RuntimeException ex) {
			LOG.debug("Unable to load class sections: %s", ex.getMessage());
			classSectionItems.clear();
			if (classSectionPlaceholder != null) {
				classSectionPlaceholder.setText(
					"Unable to load class sections."
				);
			}
			populateSectionDetails(null);
		}
	}

	private void populateSectionDetails(ClassSection section) {
		if (classSectionDetailsLabel != null) {
			if (section == null) {
				classSectionDetailsLabel.setText(
					"Select a class section to view roster details."
				);
			} else {
				StringBuilder details = new StringBuilder();
				details
					.append(section.getName())
					.append(System.lineSeparator())
					.append("Adviser: ")
					.append(section.getAdviserUsername())
					.append(System.lineSeparator())
					.append("Students: ")
					.append(section.studentCount());
				classSectionDetailsLabel.setText(details.toString());
			}
		}
		if (section == null) {
			sectionRosterItems.clear();
			if (sectionRosterPlaceholder != null) {
				sectionRosterPlaceholder.setText(
					"Select a class section to view the roster."
				);
			}
			return;
		}
		List<String> students = new ArrayList<>(section.getStudents());
		students.sort(String::compareToIgnoreCase);
		sectionRosterItems.setAll(students);
		if (sectionRosterPlaceholder != null) {
			sectionRosterPlaceholder.setText(
				students.isEmpty()
					? "No students enrolled yet."
					: "Roster loaded."
			);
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
		dashboardUpcomingItems.setAll(metrics.upcomingSchedules());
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
		if (dashboardTodaySchedulesLabel != null) {
			dashboardTodaySchedulesLabel.setText(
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
		if (dashboardSectionTotalLabel != null) {
			dashboardSectionTotalLabel.setText(
				Integer.toString(metrics.totalClassSections())
			);
		}
		if (dashboardSectionActiveLabel != null) {
			dashboardSectionActiveLabel.setText(
				"Active: " + metrics.activeClassSections()
			);
		}
		if (dashboardSectionDraftLabel != null) {
			dashboardSectionDraftLabel.setText(
				"Draft: " + metrics.draftClassSections()
			);
		}
		if (dashboardSectionArchivedLabel != null) {
			dashboardSectionArchivedLabel.setText(
				"Archived: " + metrics.archivedClassSections()
			);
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
					"No Schedules within the selected window."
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
				"Select a room to inspect Schedules."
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
					" has overlapping schedules (peak " +
					snapshot.maxConcurrentSchedules() +
					")."
				);
			}
			if (snapshot.windowMinutes() > 0 && utilization < 0.25) {
				alerts.add(
					snapshot.room().getName() +
					" utilized " +
					formatPercentage(utilization) +
					" across " +
					snapshot.scheduleCount() +
					(snapshot.scheduleCount() == 1
							? " schedule."
							: " schedules.")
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
					"Select a room to inspect Schedules."
				);
			}
			return;
		}
		if (snapshot.scheduleSlices().isEmpty()) {
			if (usageDetailPlaceholder != null) {
				usageDetailPlaceholder.setText(
					"Room has no schedules in the selected window."
				);
			}
			return;
		}
		usageDetailItems.setAll(snapshot.scheduleSlices());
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
			return "No Schedules found for " + range + ".";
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
			builder.append("No overlapping Schedules detected.");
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
			"-fx-text-fill: rgba(255,255,255,0.92); -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		Label caption = new Label(subtitle);
		caption.setStyle(
			"-fx-text-fill: rgba(255,255,255,0.72); -fx-font-size: 12px;"
		);
		valueLabel.setStyle(
			"-fx-text-fill: #ffffff; -fx-font-size: 32px; -fx-font-weight: bold; -fx-effect: dropshadow(gaussian, rgba(15,23,42,0.3), 10, 0, 0, 2);"
		);
		VBox card = new VBox(8, heading, valueLabel, caption);
		card.setPadding(UIStyles.CARD_PADDING);
		card.setMinWidth(220);
		card.setMaxWidth(260);
		card.setPrefWidth(240);
		card.setStyle(UIStyles.CARD_ALT_STYLE);
		card.setAlignment(Pos.TOP_LEFT);
		return card;
	}

	private VBox createSectionStatsCard() {
		Label heading = new Label("Class sections");
		heading.setStyle(
			"-fx-text-fill: #111111; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		dashboardSectionTotalLabel = createMetricValueLabel();
		dashboardSectionActiveLabel = createSectionDetailLabel("Active: --");
		dashboardSectionDraftLabel = createSectionDetailLabel("Draft: --");
		dashboardSectionArchivedLabel = createSectionDetailLabel(
			"Archived: --"
		);
		VBox statusBox = new VBox(
			4,
			dashboardSectionActiveLabel,
			dashboardSectionDraftLabel,
			dashboardSectionArchivedLabel
		);
		statusBox.setFillWidth(true);
		VBox card = new VBox(8, heading, dashboardSectionTotalLabel, statusBox);
		card.setPadding(UIStyles.CARD_PADDING);
		card.setMinWidth(220);
		card.setMaxWidth(260);
		card.setPrefWidth(240);
		card.setStyle(UIStyles.CARD_ALT_STYLE);
		card.setAlignment(Pos.TOP_LEFT);
		return card;
	}

	private VBox createContentCard(String title) {
		return UIStyles.createCard(title);
	}

	private Label createDashboardPlaceholder(String message) {
		Label placeholder = new Label(message);
		placeholder.setStyle(
			"-fx-text-fill: " + UIStyles.COLOR_MUTED + "; -fx-font-size: 12px;"
		);
		placeholder.setWrapText(true);
		return placeholder;
	}

	private void configureDashboardListView(ListView<?> list) {
		list.setPrefHeight(260);
		list.setFocusTraversable(false);
		list.setStyle(
			"-fx-background-color: transparent;" +
			"-fx-control-inner-background: rgba(255,255,255,0.9);" +
			"-fx-border-color: transparent;" +
			"-fx-selection-bar: " + UIStyles.COLOR_NAVY + ";" +
			"-fx-selection-bar-text: " + UIStyles.COLOR_ON_PRIMARY + ";"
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
		builder.append(scheduleDisplayName(entry.schedule()));
		String owner = entry.schedule().getScheduledBy();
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
		chooser.setTitle("Export Schedules");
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
			int count = schedulerSystem.exportSchedules(
				currentUser,
				target.toPath()
			);
			setStatus(
				"Exported " + count + " Schedule(s) to " + target.getName()
			);
			Alert alert = new Alert(Alert.AlertType.INFORMATION);
			alert.setTitle("Export Complete");
			alert.setHeaderText("Export Complete");
			alert.setContentText(
				"Saved " +
				count +
				" Schedule(s) to\n" +
				target.getAbsolutePath()
			);
			alert.showAndWait();
		} catch (IOException | RuntimeException ex) {
			showError("Export Failed", ex.getMessage());
		}
	}

	private void handleImport() {
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Import Schedules");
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
			BulkImportResult result = schedulerSystem.importSchedules(
				currentUser,
				selected.toPath()
			);
			refreshSchedules();
			StringBuilder status = new StringBuilder(
				"Imported " + result.successCount() + " Schedule(s)"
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
		String header = "Imported " + result.successCount() + " Schedule(s)";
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
		if (!result.createdSchedules().isEmpty()) {
			message.append("Created Schedules:").append(System.lineSeparator());
			appendSchedules(message, result.createdSchedules());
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

	private void appendSchedules(
		StringBuilder builder,
		List<Schedule> schedules
	) {
		int limit = Math.min(5, schedules.size());
		for (int i = 0; i < limit; i++) {
			builder
				.append("  - ")
				.append(formatSchedule(schedules.get(i)))
				.append(System.lineSeparator());
		}
		int remaining = schedules.size() - limit;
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

	private String scheduleDisplayName(Schedule schedule) {
		LocalDateTime start = scheduleStart(schedule);
		LocalDateTime end = scheduleEnd(schedule);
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

	private String formatSchedule(Schedule schedule) {
		return (
			schedule.getRoom().getName() +
			" | " +
			scheduleDisplayName(schedule) +
			" | " +
			schedule.getBookedBy()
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

	private void showSemesterDialog(Semester existing) {
		boolean creating = existing == null;
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle(creating ? "Add Semester" : "Edit Semester");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		TextField codeField = new TextField(creating ? "" : existing.getCode());
		codeField.setPromptText("Code");
		TextField nameField = new TextField(creating ? "" : existing.getName());
		nameField.setPromptText("Name");
		DatePicker startPicker = new DatePicker(
			creating ? LocalDate.now() : existing.getStartDate()
		);
		DatePicker endPicker = new DatePicker(
			creating ? LocalDate.now().plusMonths(4) : existing.getEndDate()
		);
		ComboBox<Semester.Status> statusChoice = new ComboBox<>(
			FXCollections.observableArrayList(Semester.Status.values())
		);
		statusChoice
			.getSelectionModel()
			.select(creating ? Semester.Status.PLANNED : existing.getStatus());

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("Code"), codeField);
		grid.addRow(1, new Label("Name"), nameField);
		grid.addRow(2, new Label("Start Date"), startPicker);
		grid.addRow(3, new Label("End Date"), endPicker);
		grid.addRow(4, new Label("Status"), statusChoice);
		grid.add(errorLabel, 0, 5, 2, 1);
		dialog.getDialogPane().setContent(grid);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				String code = codeField.getText().trim();
				String name = nameField.getText().trim();
				LocalDate start = Optional.ofNullable(
					startPicker.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("Start date required")
				);
				LocalDate end = Optional.ofNullable(
					endPicker.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("End date required")
				);
				Semester.Status status = Optional.ofNullable(
					statusChoice.getValue()
				).orElse(Semester.Status.PLANNED);
				if (code.isEmpty()) {
					throw new IllegalArgumentException("Code is required");
				}
				if (name.isEmpty()) {
					throw new IllegalArgumentException("Name is required");
				}
				if (creating) {
					schedulerSystem.createSemester(
						currentUser,
						code,
						name,
						start,
						end,
						status
					);
					setStatus("Created semester " + code);
				} else {
					schedulerSystem.updateSemester(
						currentUser,
						existing.getId(),
						code,
						name,
						start,
						end,
						status
					);
					setStatus("Updated semester " + code);
				}
				errorLabel.setText("");
				refreshSemesters();
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void confirmDeleteSemester(Semester semester) {
		if (semester == null) {
			return;
		}
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Delete Semester");
		alert.setHeaderText("Delete semester " + semester.getCode() + "?");
		alert.setContentText(
			"All associated class sections must be removed first."
		);
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					try {
						schedulerSystem.deleteSemester(
							currentUser,
							semester.getId()
						);
						setStatus("Deleted semester " + semester.getCode());
						refreshSemesters();
					} catch (RuntimeException ex) {
						showError("Unable to delete semester", ex.getMessage());
					}
				}
			});
	}

	private void showScheduleDialog(Schedule existing) {
		boolean creating = existing == null;
		Dialog<ScheduleForm> dialog = new Dialog<>();
		dialog.setTitle(creating ? "Create Schedule" : "Update Schedule");
		ButtonType okType = new ButtonType(
			creating ? "Create" : "Update",
			ButtonData.OK_DONE
		);
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(okType, ButtonType.CANCEL);

		List<Room> rooms = schedulerSystem.listRooms();
		ComboBox<Room> roomChoice = new ComboBox<>(
			FXCollections.observableArrayList(rooms)
		);
		roomChoice.setDisable(!creating);
		if (creating && !roomChoice.getItems().isEmpty()) {
			roomChoice.getSelectionModel().selectFirst();
		}

		DatePicker firstOccurrencePicker = new DatePicker();
		firstOccurrencePicker.setPromptText("yyyy-MM-dd");
		TextField startTimeField = new TextField();
		startTimeField.setPromptText("HH:mm");
		TextField endTimeField = new TextField();
		endTimeField.setPromptText("HH:mm");

		ComboBox<RecurrenceRule.Frequency> frequencyChoice = new ComboBox<>(
			FXCollections.observableArrayList(RecurrenceRule.Frequency.values())
		);
		frequencyChoice
			.getSelectionModel()
			.select(RecurrenceRule.Frequency.NONE);

		Spinner<Integer> intervalSpinner = new Spinner<>();
		intervalSpinner.setValueFactory(
			new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 366, 1)
		);
		intervalSpinner.setEditable(true);

		FlowPane weekdayPane = new FlowPane(6, 6);
		weekdayPane.setPrefWrapLength(260);
		List<CheckBox> weekdayChecks = new ArrayList<>(
			DayOfWeek.values().length
		);
		for (DayOfWeek day : DayOfWeek.values()) {
			CheckBox box = new CheckBox(
				day.getDisplayName(
					java.time.format.TextStyle.SHORT,
					Locale.getDefault()
				)
			);
			box.setUserData(day);
			weekdayChecks.add(box);
			weekdayPane.getChildren().add(box);
		}

		TextField monthDaysField = new TextField();
		monthDaysField.setPromptText("e.g. 1,15");

		FlowPane monthlyPatternPane = new FlowPane(6, 6);
		monthlyPatternPane.setPrefWrapLength(360);
		List<CheckBox> monthlyPatternChecks = new ArrayList<>();
		for (WeekOfMonth week : WeekOfMonth.values()) {
			for (DayOfWeek day : DayOfWeek.values()) {
				WeekdayInMonth pattern = new WeekdayInMonth(week, day);
				CheckBox box = new CheckBox(
					formatWeekdayPatternLabel(week, day, Locale.getDefault())
				);
				box.setUserData(pattern);
				monthlyPatternChecks.add(box);
				monthlyPatternPane.getChildren().add(box);
			}
		}

		DatePicker untilDatePicker = new DatePicker();
		untilDatePicker.setPromptText("yyyy-MM-dd");

		TextField occurrenceCountField = new TextField();
		occurrenceCountField.setPromptText("Leave blank for none");

		TextField skippedDatesField = new TextField();
		skippedDatesField.setPromptText("yyyy-MM-dd, yyyy-MM-dd");

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("Room"), roomChoice);
		grid.addRow(1, new Label("First Occurrence"), firstOccurrencePicker);
		grid.addRow(2, new Label("Start Time"), startTimeField);
		grid.addRow(3, new Label("End Time"), endTimeField);
		grid.addRow(4, new Label("Recurrence"), frequencyChoice);
		grid.addRow(5, new Label("Interval"), intervalSpinner);
		grid.addRow(6, new Label("Weekly Days"), weekdayPane);
		grid.addRow(7, new Label("Days of Month"), monthDaysField);
		grid.addRow(8, new Label("Weekday Pattern"), monthlyPatternPane);
		grid.addRow(9, new Label("Until"), untilDatePicker);
		grid.addRow(10, new Label("Occurrences"), occurrenceCountField);
		grid.addRow(11, new Label("Skipped Dates"), skippedDatesField);
		grid.add(errorLabel, 0, 12, 2, 1);
		dialog.getDialogPane().setContent(grid);

		if (creating) {
			LocalDate today = LocalDate.now();
			firstOccurrencePicker.setValue(today);
			startTimeField.setText("09:00");
			endTimeField.setText("10:00");
		} else {
			if (!roomChoice.getItems().contains(existing.getRoom())) {
				roomChoice.getItems().add(existing.getRoom());
			}
			roomChoice.getSelectionModel().select(existing.getRoom());
			firstOccurrencePicker.setValue(existing.getFirstOccurrenceDate());
			startTimeField.setText(existing.getStartTime().format(TIME_FORMAT));
			endTimeField.setText(existing.getEndTime().format(TIME_FORMAT));
			weekdayChecks.forEach(box -> box.setSelected(false));
			monthlyPatternChecks.forEach(box -> box.setSelected(false));
			RecurrenceRule rule = Optional.ofNullable(
				existing.getRecurrenceRule()
			).orElse(
				RecurrenceRule.builder(RecurrenceRule.Frequency.NONE).build()
			);
			if (rule.frequency() == RecurrenceRule.Frequency.WEEKLY) {
				Set<DayOfWeek> selected = new LinkedHashSet<>(
					rule.sortedWeekdays()
				);
				for (CheckBox box : weekdayChecks) {
					DayOfWeek day = (DayOfWeek) box.getUserData();
					box.setSelected(selected.contains(day));
				}
			}
			if (rule.frequency() == RecurrenceRule.Frequency.MONTHLY) {
				List<Integer> monthDays = rule.sortedMonthDays();
				if (!monthDays.isEmpty()) {
					monthDaysField.setText(
						monthDays
							.stream()
							.map(String::valueOf)
							.collect(Collectors.joining(", "))
					);
				}
				if (!rule.weekdaysInMonth().isEmpty()) {
					for (WeekdayInMonth pattern : rule.weekdaysInMonth()) {
						monthlyPatternChecks
							.stream()
							.filter(box -> pattern.equals(box.getUserData()))
							.findFirst()
							.ifPresent(box -> box.setSelected(true));
					}
				}
			}
			frequencyChoice.getSelectionModel().select(rule.frequency());
			intervalSpinner
				.getValueFactory()
				.setValue(Math.max(1, rule.interval()));
			rule.until().ifPresent(untilDatePicker::setValue);
			rule
				.occurrenceCount()
				.ifPresent(count ->
					occurrenceCountField.setText(Integer.toString(count))
				);
			if (!existing.getSkippedDates().isEmpty()) {
				skippedDatesField.setText(
					existing
						.getSkippedDates()
						.stream()
						.sorted()
						.map(LocalDate::toString)
						.collect(Collectors.joining(", "))
				);
			}
		}

		Runnable refreshRecurrenceControls = () -> {
			RecurrenceRule.Frequency selectedFrequency =
				frequencyChoice.getValue();
			if (selectedFrequency == null) {
				selectedFrequency = RecurrenceRule.Frequency.NONE;
			}
			boolean recurring =
				selectedFrequency != RecurrenceRule.Frequency.NONE;
			intervalSpinner.setDisable(!recurring);
			untilDatePicker.setDisable(!recurring);
			occurrenceCountField.setDisable(!recurring);
			weekdayPane.setDisable(
				selectedFrequency != RecurrenceRule.Frequency.WEEKLY
			);
			monthDaysField.setDisable(
				selectedFrequency != RecurrenceRule.Frequency.MONTHLY
			);
			monthlyPatternPane.setDisable(
				selectedFrequency != RecurrenceRule.Frequency.MONTHLY
			);
		};
		refreshRecurrenceControls.run();

		frequencyChoice
			.valueProperty()
			.addListener((obs, old, freq) -> {
				refreshRecurrenceControls.run();
				if (freq == RecurrenceRule.Frequency.WEEKLY) {
					boolean anySelected = weekdayChecks
						.stream()
						.anyMatch(CheckBox::isSelected);
					if (!anySelected) {
						LocalDate date = firstOccurrencePicker.getValue();
						if (date != null) {
							DayOfWeek day = date.getDayOfWeek();
							weekdayChecks
								.stream()
								.filter(box -> box.getUserData() == day)
								.findFirst()
								.ifPresent(box -> box.setSelected(true));
						}
					}
				} else if (freq == RecurrenceRule.Frequency.MONTHLY) {
					ensureMonthlyDefaults(
						firstOccurrencePicker.getValue(),
						monthDaysField,
						monthlyPatternChecks
					);
				}
			});

		firstOccurrencePicker
			.valueProperty()
			.addListener((obs, old, date) -> {
				if (date == null) {
					return;
				}
				RecurrenceRule.Frequency frequency = frequencyChoice.getValue();
				if (frequency == RecurrenceRule.Frequency.WEEKLY) {
					boolean anySelected = weekdayChecks
						.stream()
						.anyMatch(CheckBox::isSelected);
					if (!anySelected) {
						DayOfWeek day = date.getDayOfWeek();
						weekdayChecks
							.stream()
							.filter(box -> box.getUserData() == day)
							.findFirst()
							.ifPresent(box -> box.setSelected(true));
					}
				} else if (frequency == RecurrenceRule.Frequency.MONTHLY) {
					ensureMonthlyDefaults(
						date,
						monthDaysField,
						monthlyPatternChecks
					);
				}
			});

		final ScheduleForm[] resultHolder = new ScheduleForm[1];
		Button okButton = (Button) dialog.getDialogPane().lookupButton(okType);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				Room room = creating
					? roomChoice.getValue()
					: existing.getRoom();
				if (room == null) {
					throw new IllegalArgumentException("Select a room");
				}
				LocalDate firstDate = Optional.ofNullable(
					firstOccurrencePicker.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException(
						"First occurrence date required"
					)
				);
				LocalTime startTime = parseTimeStrict(
					startTimeField.getText(),
					"Start time must match HH:mm"
				);
				LocalTime endTime = parseTimeStrict(
					endTimeField.getText(),
					"End time must match HH:mm"
				);
				if (!startTime.isBefore(endTime)) {
					throw new IllegalArgumentException(
						"End time must be after start time"
					);
				}
				RecurrenceRule.Frequency frequency = Optional.ofNullable(
					frequencyChoice.getValue()
				).orElse(RecurrenceRule.Frequency.NONE);
				RecurrenceRule.Builder builder = RecurrenceRule.builder(
					frequency
				);
				if (frequency != RecurrenceRule.Frequency.NONE) {
					Integer interval = intervalSpinner.getValue();
					if (interval == null || interval < 1) {
						throw new IllegalArgumentException(
							"Interval must be at least 1"
						);
					}
					builder.interval(interval);
					if (frequency == RecurrenceRule.Frequency.WEEKLY) {
						List<DayOfWeek> selectedDays = weekdayChecks
							.stream()
							.filter(CheckBox::isSelected)
							.map(box -> (DayOfWeek) box.getUserData())
							.toList();
						if (selectedDays.isEmpty()) {
							throw new IllegalArgumentException(
								"Select at least one weekday"
							);
						}
						selectedDays.forEach(builder::addDayOfWeek);
					}
					if (frequency == RecurrenceRule.Frequency.MONTHLY) {
						List<Integer> monthDays = parseDaysOfMonth(
							monthDaysField.getText()
						);
						if (!monthDays.isEmpty()) {
							monthDays.forEach(builder::addDayOfMonth);
						}
						List<WeekdayInMonth> weekdayPatterns =
							selectedWeekdayPatterns(monthlyPatternChecks);
						if (!weekdayPatterns.isEmpty()) {
							weekdayPatterns.forEach(builder::addWeekdayInMonth);
						}
					}
					LocalDate until = untilDatePicker.getValue();
					if (until != null && until.isBefore(firstDate)) {
						throw new IllegalArgumentException(
							"Until date must be on or after the first occurrence"
						);
					}
					builder.until(until);
					String occurrenceText = occurrenceCountField.getText();
					if (occurrenceText != null && !occurrenceText.isBlank()) {
						int occurrences = parsePositiveInteger(
							occurrenceText.trim(),
							"Occurrence count must be a whole number"
						);
						builder.occurrenceCount(occurrences);
					}
				}
				RecurrenceRule recurrenceRule = builder.build();
				List<LocalDate> skippedDates = parseSkippedDates(
					skippedDatesField.getText(),
					firstDate
				);
				resultHolder[0] = new ScheduleForm(
					room,
					firstDate,
					startTime,
					endTime,
					recurrenceRule,
					skippedDates
				);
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
						Schedule created = schedulerSystem.createSchedule(
							currentUser,
							form.room().getName(),
							form.firstDate(),
							form.startTime(),
							form.endTime(),
							form.recurrenceRule(),
							form.skippedDates()
						);
						setStatus(
							"Created Schedule " + scheduleDisplayName(created)
						);
					} else {
						schedulerSystem.updateSchedule(
							currentUser,
							existing.getId(),
							form.firstDate(),
							form.startTime(),
							form.endTime(),
							form.recurrenceRule(),
							form.skippedDates()
						);
						setStatus(
							"Updated Schedule " + scheduleDisplayName(existing)
						);
					}
					refreshSchedules();
				} catch (IllegalStateException conflict) {
					handleScheduleConflict(creating, existing, form, conflict);
				} catch (RuntimeException ex) {
					showError("Schedule error", ex.getMessage());
				}
			});
	}

	private void showClassSectionDialog(ClassSection existing) {
		boolean creating = existing == null;
		List<Semester> semesters = schedulerSystem.listSemesters(currentUser);
		if (semesters.isEmpty()) {
			showError(
				"No Semesters",
				"Create a semester before adding class sections."
			);
			return;
		}
		List<User> adviserCandidates;
		try {
			adviserCandidates = schedulerSystem
				.listUsers(currentUser)
				.stream()
				.filter(
					user ->
						user.getRole() == Role.TEACHER ||
						user.getRole() == Role.ADMIN
				)
				.toList();
		} catch (SecurityException ex) {
			adviserCandidates = List.of(currentUser);
		}
		if (adviserCandidates.isEmpty()) {
			showError(
				"No Advisers",
				"Create a teacher or admin account to assign as the adviser."
			);
			return;
		}

		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle(creating ? "Add Class Section" : "Edit Class Section");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		ComboBox<Semester> semesterChoice = new ComboBox<>(
			FXCollections.observableArrayList(semesters)
		);
		Semester defaultSemester = existing == null
			? resolveDefaultSemesterSelection(semesters)
			: semesters
				.stream()
				.filter(semester ->
					semester.getId().equals(existing.getSemesterId())
				)
				.findFirst()
				.orElse(semesters.get(0));
		semesterChoice.getSelectionModel().select(defaultSemester);
		semesterChoice.setDisable(!creating);

		TextField nameField = new TextField(creating ? "" : existing.getName());
		nameField.setPromptText("Section name");

		ComboBox<User> adviserChoice = new ComboBox<>(
			FXCollections.observableArrayList(adviserCandidates)
		);
		adviserChoice.setCellFactory(list ->
			new ListCell<>() {
				@Override
				protected void updateItem(User item, boolean empty) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						return;
					}
					setText(
						item.getUsername() + " (" + item.getRole().name() + ")"
					);
				}
			}
		);
		adviserChoice.setButtonCell(
			new ListCell<>() {
				@Override
				protected void updateItem(User item, boolean empty) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						return;
					}
					setText(
						item.getUsername() + " (" + item.getRole().name() + ")"
					);
				}
			}
		);
		User defaultAdviser = existing == null
			? adviserCandidates.get(0)
			: adviserCandidates
				.stream()
				.filter(user ->
					user
						.getUsername()
						.equalsIgnoreCase(existing.getAdviserUsername())
				)
				.findFirst()
				.orElse(adviserCandidates.get(0));
		adviserChoice.getSelectionModel().select(defaultAdviser);

		TextArea rosterArea = new TextArea();
		rosterArea.setPromptText(
			"Enter student usernames, one per line (optional)"
		);
		rosterArea.setPrefRowCount(6);
		rosterArea.setText(
			existing == null
				? ""
				: String.join(System.lineSeparator(), existing.getStudents())
		);

		Label rosterHint = new Label(
			"Students must already exist as accounts and be assigned the student role."
		);
		rosterHint.setStyle(
			"-fx-font-size: 11px; -fx-text-fill: -fx-secondary-text;"
		);

		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("Semester"), semesterChoice);
		grid.addRow(1, new Label("Name"), nameField);
		grid.addRow(2, new Label("Adviser"), adviserChoice);
		grid.addRow(3, new Label("Roster"), rosterArea);
		grid.add(rosterHint, 1, 4);
		grid.add(errorLabel, 0, 5, 2, 1);
		dialog.getDialogPane().setContent(grid);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				Semester semester = Optional.ofNullable(
					semesterChoice.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("Semester is required")
				);
				User adviser = Optional.ofNullable(
					adviserChoice.getValue()
				).orElseThrow(() ->
					new IllegalArgumentException("Adviser is required")
				);
				String name = nameField.getText().trim();
				if (name.isEmpty()) {
					throw new IllegalArgumentException("Name is required");
				}
				List<String> rosterEntries = parseRosterInput(
					rosterArea.getText()
				);
				if (creating) {
					ClassSection created = schedulerSystem.createClassSection(
						currentUser,
						semester.getId(),
						name,
						adviser.getUsername(),
						rosterEntries
					);
					setStatus("Created class section " + created.getName());
				} else {
					schedulerSystem.updateClassSection(
						currentUser,
						existing.getId(),
						name,
						adviser.getUsername(),
						rosterEntries
					);
					setStatus("Updated class section " + name);
				}
				refreshClassSections();
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private Semester resolveDefaultSemesterSelection(List<Semester> semesters) {
		if (semesters.isEmpty()) {
			return null;
		}
		if (classSectionFilterSemesterId == null) {
			return semesters.get(0);
		}
		return semesters
			.stream()
			.filter(semester ->
				semester.getId().equals(classSectionFilterSemesterId)
			)
			.findFirst()
			.orElse(semesters.get(0));
	}

	private List<String> parseRosterInput(String rawInput) {
		if (rawInput == null || rawInput.isBlank()) {
			return List.of();
		}
		String[] tokens = rawInput.split("[\\n,]");
		List<String> usernames = new ArrayList<>();
		for (String token : tokens) {
			String trimmed = token.trim();
			if (!trimmed.isEmpty()) {
				usernames.add(trimmed);
			}
		}
		return usernames;
	}

	private String resolveSemesterName(UUID semesterId) {
		if (semesterId == null) {
			return "-";
		}
		Optional<String> cached = semesterItems
			.stream()
			.filter(semester -> semester.getId().equals(semesterId))
			.map(Semester::getName)
			.findFirst();
		if (cached.isPresent()) {
			return cached.get();
		}
		try {
			return schedulerSystem
				.listSemesters(currentUser)
				.stream()
				.filter(semester -> semester.getId().equals(semesterId))
				.map(Semester::getName)
				.findFirst()
				.orElse("Unknown");
		} catch (RuntimeException ex) {
			return "Unknown";
		}
	}

	private void confirmDeleteClassSection(ClassSection section) {
		if (section == null) {
			return;
		}
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Delete Class Section");
		alert.setHeaderText("Delete section " + section.getName() + "?");
		alert.setContentText("This will remove its roster entries.");
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					try {
						schedulerSystem.deleteClassSection(
							currentUser,
							section.getId()
						);
						setStatus("Deleted class section " + section.getName());
						refreshClassSections();
					} catch (RuntimeException ex) {
						showError(
							"Unable to delete class section",
							ex.getMessage()
						);
					}
				}
			});
	}

	private void showEnrollStudentDialog(ClassSection section) {
		if (section == null) {
			return;
		}
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Enroll Student");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);
		Label prompt = new Label(
			"Enter the username to enroll in " + section.getName()
		);
		TextField usernameField = new TextField(currentUser.getUsername());
		usernameField.setPromptText("Username");
		Label errorLabel = new Label();
		errorLabel.setStyle("-fx-text-fill: red;");
		VBox container = new VBox(10, prompt, usernameField, errorLabel);
		dialog.getDialogPane().setContent(container);
		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(ButtonType.OK);
		okButton.addEventFilter(ActionEvent.ACTION, event -> {
			try {
				String username = usernameField.getText().trim();
				if (username.isEmpty()) {
					throw new IllegalArgumentException("Username is required");
				}
				schedulerSystem.enrollStudentInClassSection(
					currentUser,
					section.getId(),
					username
				);
				setStatus("Enrolled " + username + " to " + section.getName());
				refreshClassSections();
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});
		dialog.showAndWait();
	}

	private void handleRemoveSelectedStudent() {
		if (classSectionTable == null || sectionRosterTable == null) {
			return;
		}
		ClassSection section = classSectionTable
			.getSelectionModel()
			.getSelectedItem();
		String student = sectionRosterTable
			.getSelectionModel()
			.getSelectedItem();
		if (section == null || student == null) {
			return;
		}
		try {
			schedulerSystem.removeStudentFromClassSection(
				currentUser,
				section.getId(),
				student
			);
			setStatus("Removed " + student + " from " + section.getName());
			refreshClassSections();
		} catch (RuntimeException ex) {
			showError("Unable to update roster", ex.getMessage());
		}
	}

	private void handleSelfEnrollment() {
		if (classSectionTable == null || currentUser == null) {
			return;
		}
		ClassSection section = classSectionTable
			.getSelectionModel()
			.getSelectedItem();
		if (section == null) {
			return;
		}
		try {
			schedulerSystem.enrollStudentInClassSection(
				currentUser,
				section.getId(),
				currentUser.getUsername()
			);
			setStatus(
				"Joined section " +
				section.getName() +
				" as " +
				currentUser.getUsername()
			);
			refreshClassSections();
		} catch (RuntimeException ex) {
			showError("Unable to join section", ex.getMessage());
		}
	}

	private void handleSelfRemoval() {
		if (classSectionTable == null || currentUser == null) {
			return;
		}
		ClassSection section = classSectionTable
			.getSelectionModel()
			.getSelectedItem();
		if (section == null) {
			return;
		}
		try {
			schedulerSystem.removeStudentFromClassSection(
				currentUser,
				section.getId(),
				currentUser.getUsername()
			);
			setStatus("Left section " + section.getName());
			refreshClassSections();
		} catch (RuntimeException ex) {
			showError("Unable to leave section", ex.getMessage());
		}
	}

	private void confirmDeleteSchedule(Schedule schedule) {
		String displayName = scheduleDisplayName(schedule);
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Cancel Schedule");
		alert.setHeaderText("Cancel Schedule " + displayName + "?");
		alert.setContentText(
			schedule.getRoom().getName() + System.lineSeparator() + displayName
		);
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					try {
						schedulerSystem.cancelSchedule(
							currentUser,
							schedule.getId()
						);
						setStatus("Cancelled Schedule " + displayName);
						refreshSchedules();
					} catch (RuntimeException ex) {
						showError("Unable to cancel Schedule", ex.getMessage());
					}
				}
			});
	}

	private void handleBulkCancelSchedules() {
		if (scheduleTable == null || currentUser == null) {
			return;
		}
		List<Schedule> selected = new ArrayList<>(
			scheduleTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}
		List<Schedule> eligible = new ArrayList<>();
		List<Schedule> omitted = new ArrayList<>();
		for (Schedule candidate : selected) {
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
			info.setHeaderText("No Schedules can be cancelled together.");
			info.setContentText(
				"Selected Schedules require individual attention."
			);
			info.showAndWait();
			return;
		}
		Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
		confirm.setTitle("Cancel Schedules");
		confirm.setHeaderText(
			"Cancel " +
			eligible.size() +
			(eligible.size() == 1 ? " Schedule?" : " Schedules?")
		);
		StringBuilder message = new StringBuilder();
		message
			.append("The following Schedules will be cancelled:")
			.append(System.lineSeparator());
		appendSchedules(message, eligible);
		if (!omitted.isEmpty()) {
			message.append(System.lineSeparator());
			message
				.append("Omitting ")
				.append(omitted.size())
				.append(omitted.size() == 1 ? " Schedule" : " Schedules")
				.append(" that require individual attention.");
		}
		confirm.setContentText(message.toString().trim());
		confirm
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					List<UUID> ids = eligible
						.stream()
						.map(Schedule::getId)
						.toList();
					try {
						BulkCancellationResult result =
							schedulerSystem.cancelSchedules(currentUser, ids);
						refreshSchedules();
						scheduleTable.getSelectionModel().clearSelection();
						updateBulkActions();
						int cancelledCount = result.cancelled().size();
						int skippedCount = result.skipped().size();
						int omittedCount = omitted.size();
						StringBuilder status = new StringBuilder();
						status
							.append("Cancelled ")
							.append(cancelledCount)
							.append(
								cancelledCount == 1 ? " Schedule" : " Schedules"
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
								appendSchedules(details, result.cancelled());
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
													? "Schedule no longer exists"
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
								appendSchedules(details, omitted);
							}
							summary.setContentText(details.toString().trim());
							summary.showAndWait();
						}
					} catch (RuntimeException ex) {
						showError(
							"Unable to cancel Schedules",
							ex.getMessage()
						);
					}
				}
			});
	}

	private boolean canBulkCancel(Schedule schedule) {
		if (schedule == null || currentUser == null) {
			return false;
		}
		if (currentUser.getRole().canManageAllBookings()) {
			return true;
		}
		return schedule.isOwnedBy(currentUser.getUsername());
	}

	private void updateBulkActions() {
		if (bulkCancelButton == null || scheduleTable == null) {
			return;
		}
		if (
			currentUser == null || !currentUser.getRole().canManageAllBookings()
		) {
			bulkCancelButton.setDisable(true);
			return;
		}
		boolean hasEligible = false;
		for (Schedule schedule : scheduleTable
			.getSelectionModel()
			.getSelectedItems()) {
			if (schedule != null && canBulkCancel(schedule)) {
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
		roleChoice.getSelectionModel().select(Role.STUDENT);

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

	private LocalDateTime scheduleStart(Schedule schedule) {
		Objects.requireNonNull(schedule, "schedule");
		return schedule
			.getFirstOccurrenceDate()
			.atTime(schedule.getStartTime());
	}

	private LocalDateTime scheduleEnd(Schedule schedule) {
		Objects.requireNonNull(schedule, "schedule");
		return schedule.getFirstOccurrenceDate().atTime(schedule.getEndTime());
	}

	private static String formatWeekdayPatternLabel(
		WeekOfMonth week,
		DayOfWeek day,
		Locale locale
	) {
		String weekLabel =
			switch (week) {
				case FIRST -> "1st";
				case SECOND -> "2nd";
				case THIRD -> "3rd";
				case FOURTH -> "4th";
				case LAST -> "Last";
			};
		String dayLabel = day.getDisplayName(TextStyle.SHORT, locale);
		return weekLabel + " " + dayLabel;
	}

	private static List<WeekdayInMonth> selectedWeekdayPatterns(
		List<CheckBox> patternChecks
	) {
		if (patternChecks == null || patternChecks.isEmpty()) {
			return List.of();
		}
		List<WeekdayInMonth> selections = new ArrayList<>();
		for (CheckBox box : patternChecks) {
			if (box.isSelected()) {
				Object data = box.getUserData();
				if (data instanceof WeekdayInMonth pattern) {
					selections.add(pattern);
				}
			}
		}
		return selections.isEmpty() ? List.of() : List.copyOf(selections);
	}

	private static void ensureMonthlyDefaults(
		LocalDate anchor,
		TextField monthDaysField,
		List<CheckBox> patternChecks
	) {
		if (anchor == null || patternChecks == null) {
			return;
		}
		boolean hasMonthDay =
			monthDaysField.getText() != null &&
			!monthDaysField.getText().isBlank();
		boolean hasPattern = patternChecks
			.stream()
			.anyMatch(CheckBox::isSelected);
		if (hasMonthDay || hasPattern) {
			return;
		}
		WeekdayInMonth defaultPattern = new WeekdayInMonth(
			resolveWeekOfMonth(anchor),
			anchor.getDayOfWeek()
		);
		patternChecks
			.stream()
			.filter(box -> defaultPattern.equals(box.getUserData()))
			.findFirst()
			.ifPresent(box -> box.setSelected(true));
	}

	private static WeekOfMonth resolveWeekOfMonth(LocalDate date) {
		int day = date.getDayOfMonth();
		if (day > 28) {
			return WeekOfMonth.LAST;
		}
		int ordinal = ((day - 1) / 7) + 1;
		return switch (ordinal) {
			case 1 -> WeekOfMonth.FIRST;
			case 2 -> WeekOfMonth.SECOND;
			case 3 -> WeekOfMonth.THIRD;
			case 4 -> WeekOfMonth.FOURTH;
			default -> WeekOfMonth.LAST;
		};
	}

	private static LocalTime parseTimeStrict(String text, String errorMessage) {
		if (text == null || text.isBlank()) {
			throw new IllegalArgumentException(errorMessage);
		}
		try {
			return LocalTime.parse(text.trim(), TIME_FORMAT);
		} catch (DateTimeParseException ex) {
			throw new IllegalArgumentException(errorMessage);
		}
	}

	private static int parsePositiveInteger(String text, String errorMessage) {
		try {
			int value = Integer.parseInt(text);
			if (value < 0) {
				throw new IllegalArgumentException(
					"Occurrence count cannot be negative"
				);
			}
			return value;
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException(errorMessage);
		}
	}

	private static List<Integer> parseDaysOfMonth(String input) {
		if (input == null || input.isBlank()) {
			return List.of();
		}
		LinkedHashSet<Integer> values = new LinkedHashSet<>();
		String[] tokens = input.split(",");
		for (String token : tokens) {
			if (token == null || token.isBlank()) {
				continue;
			}
			int value;
			try {
				value = Integer.parseInt(token.trim());
			} catch (NumberFormatException ex) {
				throw new IllegalArgumentException(
					"Days of month must be numbers between 1 and 31"
				);
			}
			if (value < 1 || value > 31) {
				throw new IllegalArgumentException(
					"Day of month out of range: " + value
				);
			}
			values.add(value);
		}
		return List.copyOf(values);
	}

	private static List<LocalDate> parseSkippedDates(
		String input,
		LocalDate firstOccurrence
	) {
		if (input == null || input.isBlank()) {
			return List.of();
		}
		LinkedHashSet<LocalDate> dates = new LinkedHashSet<>();
		String[] tokens = input.split("[\\s,]+");
		for (String token : tokens) {
			if (token == null || token.isBlank()) {
				continue;
			}
			LocalDate date;
			try {
				date = LocalDate.parse(token.trim());
			} catch (DateTimeParseException ex) {
				throw new IllegalArgumentException(
					"Skipped dates must use yyyy-MM-dd"
				);
			}
			if (date.isBefore(firstOccurrence)) {
				throw new IllegalArgumentException(
					"Skipped dates cannot be before the first occurrence"
				);
			}
			dates.add(date);
		}
		return List.copyOf(dates);
	}

	private void loadScheduleAudit(Schedule schedule) {
		if (scheduleAuditTable == null) {
			return;
		}
		scheduleAuditPlaceholder.setText("Select a Schedule to view history.");
		if (schedule == null) {
			scheduleAuditItems.clear();
			return;
		}
		try {
			scheduleAuditItems.setAll(
				schedulerSystem.getAuditHistoryForSchedule(
					currentUser,
					schedule.getId()
				)
			);
			if (scheduleAuditItems.isEmpty()) {
				scheduleAuditPlaceholder.setText("No changes recorded yet.");
			}
		} catch (SecurityException ex) {
			scheduleAuditItems.clear();
			scheduleAuditPlaceholder.setText(
				"You do not have permission to view this history."
			);
		}
	}

	private void loadAttendees(Schedule schedule) {
		if (attendeeTable == null || attendeePlaceholder == null) {
			return;
		}
		attendeeItems.clear();
		currentUserIsAttendee = false;
		currentUserAttendanceStatus = null;
		attendeePlaceholder.setText("Select a Schedule to view attendees.");
		if (schedule == null) {
			updateAttendeeButtons(null);
			return;
		}
		try {
			List<AttendanceSnapshot> snapshots =
				schedulerSystem.listScheduleAttendees(
					currentUser,
					schedule.getId()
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
			updateAttendeeButtons(schedule);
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

	private void updateAttendeeButtons(Schedule schedule) {
		if (
			inviteAttendeesButton == null ||
			remindAttendeesButton == null ||
			acceptInviteButton == null ||
			declineInviteButton == null
		) {
			return;
		}
		boolean canManage = canManageAttendees(schedule);
		inviteAttendeesButton.setDisable(!canManage);
		remindAttendeesButton.setDisable(!canManage);
		boolean canRespond = canRespondToInvitation(schedule);
		boolean alreadyAccepted =
			currentUserAttendanceStatus == AttendanceStatus.ACCEPTED;
		boolean alreadyDeclined =
			currentUserAttendanceStatus == AttendanceStatus.DECLINED;
		acceptInviteButton.setDisable(!canRespond || alreadyAccepted);
		declineInviteButton.setDisable(!canRespond || alreadyDeclined);
	}

	private void showInviteDialog(Schedule schedule) {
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
					schedule.getId(),
					usernames,
					autoAcceptBox.isSelected()
				);
				setStatus(
					"Invited attendees to Schedule " +
					scheduleDisplayName(schedule)
				);
				loadAttendees(schedule);
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void showReminderDialog(Schedule schedule) {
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
				schedulerSystem.sendScheduleReminder(
					currentUser,
					schedule.getId(),
					includePendingBox.isSelected(),
					noteArea.getText().trim()
				);
				setStatus(
					"Sent reminder for Schedule " +
					scheduleDisplayName(schedule)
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

	private void respondToInvitation(
		Schedule schedule,
		AttendanceStatus status
	) {
		try {
			schedulerSystem.respondToInvitation(
				currentUser,
				schedule.getId(),
				status
			);
			setStatus(
				"Updated RSVP to " +
				status.name().toLowerCase(Locale.ROOT) +
				" for Schedule " +
				scheduleDisplayName(schedule)
			);
			loadAttendees(schedule);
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

	private boolean canManageAttendees(Schedule schedule) {
		if (schedule == null || currentUser == null) {
			return false;
		}
		return (
			currentUser.getRole().canManageAllBookings() ||
			schedule.getBookedBy().equalsIgnoreCase(currentUser.getUsername())
		);
	}

	private boolean canRespondToInvitation(Schedule schedule) {
		if (schedule == null || currentUser == null) {
			return false;
		}
		if (
			schedule.getBookedBy().equalsIgnoreCase(currentUser.getUsername())
		) {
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

	private void handleScheduleConflict(
		boolean creating,
		Schedule existing,
		ScheduleForm requested,
		IllegalStateException conflict
	) {
		LocalDateTime requestedStart = requested.firstOccurrenceStart();
		LocalDateTime requestedEnd = requested.firstOccurrenceEnd();
		List<Schedule> conflicts = schedulerSystem.findConflicts(
			requested.room().getName(),
			List.of(new TimeSlot(requestedStart, requestedEnd)),
			creating ? null : existing.getId()
		);
		List<ConflictResolutionSuggestion> suggestions = new ArrayList<>(
			schedulerSystem.suggestAlternatives(
				requested.room().getName(),
				requestedStart,
				requestedEnd,
				creating ? null : existing.getId()
			)
		);
		if (!creating && existing != null) {
			suggestions.removeIf(
				suggestion ->
					suggestion.type() !=
						ConflictResolutionSuggestion.Type.ADJUST_TIME ||
					suggestion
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
		Schedule existing,
		ScheduleForm requested,
		String conflictMessage,
		List<ConflictResolutionSuggestion> suggestions,
		List<Schedule> conflicts
	) {
		boolean canOverwrite = schedulerSystem.canOverwriteSchedules(
			currentUser,
			conflicts
		);
		if (suggestions.isEmpty() && !canOverwrite) {
			showError(
				"Schedule conflict",
				conflictMessage +
				System.lineSeparator() +
				"No automated alternatives were found."
			);
			return;
		}
		Dialog<ConflictResolutionSuggestion> dialog = new Dialog<>();
		dialog.setTitle("Resolve Schedule Conflict");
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
				schedulerSystem.overwriteSchedules(currentUser, conflicts);
				applyOverwrite(creating, existing, requested);
				dialog.close();
			} catch (RuntimeException ex) {
				showError("Unable to overwrite Schedules", ex.getMessage());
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
				applySuggestion(selection, creating, existing, requested)
			);
	}

	private void applySuggestion(
		ConflictResolutionSuggestion suggestion,
		boolean creating,
		Schedule existing,
		ScheduleForm requested
	) {
		try {
			if (creating) {
				Schedule created = schedulerSystem.createSchedule(
					currentUser,
					suggestion.roomName(),
					suggestion.start().toLocalDate(),
					suggestion.start().toLocalTime(),
					suggestion.end().toLocalTime(),
					requested.recurrenceRule(),
					requested.skippedDates()
				);
				setStatus(
					"Created Schedule " +
					scheduleDisplayName(created) +
					" via assistant"
				);
			} else if (existing != null) {
				schedulerSystem.updateSchedule(
					currentUser,
					existing.getId(),
					suggestion.start().toLocalDate(),
					suggestion.start().toLocalTime(),
					suggestion.end().toLocalTime(),
					requested.recurrenceRule(),
					requested.skippedDates()
				);
				setStatus(
					"Updated Schedule " +
					scheduleDisplayName(existing) +
					" via assistant"
				);
			}
			refreshSchedules();
		} catch (IllegalStateException retryConflict) {
			showError("Unable to apply suggestion", retryConflict.getMessage());
		} catch (RuntimeException ex) {
			showError("Unable to apply suggestion", ex.getMessage());
		}
	}

	private void applyOverwrite(
		boolean creating,
		Schedule existing,
		ScheduleForm requested
	) {
		try {
			if (creating) {
				Schedule created = schedulerSystem.createSchedule(
					currentUser,
					requested.room().getName(),
					requested.firstDate(),
					requested.startTime(),
					requested.endTime(),
					requested.recurrenceRule(),
					requested.skippedDates()
				);
				setStatus(
					"Created Schedule " +
					scheduleDisplayName(created) +
					" after overwriting"
				);
			} else if (existing != null) {
				schedulerSystem.updateSchedule(
					currentUser,
					existing.getId(),
					requested.firstDate(),
					requested.startTime(),
					requested.endTime(),
					requested.recurrenceRule(),
					requested.skippedDates()
				);
				setStatus(
					"Updated Schedule " +
					scheduleDisplayName(existing) +
					" after overwriting"
				);
			}
			refreshSchedules();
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

	private record ScheduleForm(
		Room room,
		LocalDate firstDate,
		LocalTime startTime,
		LocalTime endTime,
		RecurrenceRule recurrenceRule,
		List<LocalDate> skippedDates
	) {
		ScheduleForm {
			Objects.requireNonNull(room, "room");
			Objects.requireNonNull(firstDate, "firstDate");
			Objects.requireNonNull(startTime, "startTime");
			Objects.requireNonNull(endTime, "endTime");
			Objects.requireNonNull(recurrenceRule, "recurrenceRule");
			skippedDates = skippedDates == null
				? List.of()
				: List.copyOf(skippedDates);
		}

		LocalDateTime firstOccurrenceStart() {
			return firstDate.atTime(startTime);
		}

		LocalDateTime firstOccurrenceEnd() {
			return firstDate.atTime(endTime);
		}
	}
}
