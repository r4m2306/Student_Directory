package scheduler.ui.sections;

import static scheduler.ui.ViewFormatters.DATE_TIME_FORMAT;
import static scheduler.ui.ViewFormatters.TIME_FORMAT;
import static scheduler.ui.ViewFormatters.formatSchedule;
import static scheduler.ui.ViewFormatters.nullToEmpty;
import static scheduler.ui.ViewFormatters.scheduleDisplayName;

import java.io.File;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import scheduler.model.AttendanceSnapshot;
import scheduler.model.AuditLogEntry;
import scheduler.model.ConflictResolutionSuggestion;
import scheduler.model.RecurrenceRule;
import scheduler.model.RecurrenceRule.WeekOfMonth;
import scheduler.model.RecurrenceRule.WeekdayInMonth;
import scheduler.model.Room;
import scheduler.model.Schedule;
import scheduler.model.Schedule.AttendanceStatus;
import scheduler.model.TimeSlot;
import scheduler.service.bulk.BulkCancellationResult;
import scheduler.service.bulk.BulkImportResult;
import scheduler.ui.UIStyles;

/**
 * Encapsulates booking management including RSVP handling and bulk actions.
 */
public final class BookingsSection implements MainViewSection {

	private final SectionContext context;

	private Parent root;
	private TableView<Schedule> bookingTable;
	private TableView<AttendanceSnapshot> attendeeTable;
	private TableView<AuditLogEntry> auditTable;
	private Label bookingAuditPlaceholder;
	private Label attendeePlaceholder;
	private Button bulkCancelButton;
	private Button inviteAttendeesButton;
	private Button remindAttendeesButton;
	private Button acceptInviteButton;
	private Button declineInviteButton;

	private final ObservableList<Schedule> bookingItems =
		FXCollections.observableArrayList();
	private final ObservableList<AttendanceSnapshot> attendeeItems =
		FXCollections.observableArrayList();
	private final ObservableList<AuditLogEntry> auditItems =
		FXCollections.observableArrayList();

	private boolean currentUserIsAttendee;
	private AttendanceStatus currentUserAttendanceStatus;

	public BookingsSection(SectionContext context) {
		this.context = context;
	}

	@Override
	public Parent getView() {
		if (root == null) {
			root = buildView();
			refresh();
		}
		return root;
	}

	@Override
	public void onShow() {
		refresh();
	}

	public void refresh() {
		bookingItems.setAll(
			context.schedulerSystem().listSchedules(context.currentUser())
		);
		if (bookingTable != null) {
			Schedule selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			loadAudit(selected);
			loadAttendees(selected);
		}
		updateBulkActions();
	}

	private Parent buildView() {
		bookingTable = new TableView<>();
		bookingTable.setItems(bookingItems);
		bookingTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		bookingTable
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
		startCol.setCellValueFactory(data -> {
			Schedule schedule = data.getValue();
			LocalDateTime start = schedule
				.getFirstOccurrenceDate()
				.atTime(schedule.getStartTime());
			return new javafx.beans.property.SimpleStringProperty(
				start.format(DATE_TIME_FORMAT)
			);
		});

		TableColumn<Schedule, String> endCol = new TableColumn<>("End");
		endCol.setCellValueFactory(data -> {
			Schedule schedule = data.getValue();
			LocalDateTime end = schedule
				.getFirstOccurrenceDate()
				.atTime(schedule.getEndTime());
			return new javafx.beans.property.SimpleStringProperty(
				end.format(DATE_TIME_FORMAT)
			);
		});

		TableColumn<Schedule, String> recurrenceCol = new TableColumn<>(
			"Recurrence"
		);
		recurrenceCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				describeRecurrence(data.getValue())
			)
		);
		recurrenceCol.setSortable(false);

		TableColumn<Schedule, String> ownerCol = new TableColumn<>("Booked By");
		ownerCol.setCellValueFactory(data ->
			new javafx.beans.property.SimpleStringProperty(
				data.getValue().getBookedBy()
			)
		);

		bookingTable
			.getColumns()
			.setAll(
				List.of(
					scheduleCol,
					roomCol,
					startCol,
					endCol,
					recurrenceCol,
					ownerCol
				)
			);
		bookingTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, old, current) -> {
				loadAudit(current);
				loadAttendees(current);
			});
		bookingTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Schedule>) change -> updateBulkActions()
			);
		bookingTable.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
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

		Button refreshAttendeesButton = new Button("Refresh Attendees");
		refreshAttendeesButton.setOnAction(event ->
			loadAttendees(bookingTable.getSelectionModel().getSelectedItem())
		);

		inviteAttendeesButton = new Button("Invite Attendees");
		inviteAttendeesButton.setOnAction(event -> {
			Schedule selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showInviteDialog(selected);
			}
		});

		acceptInviteButton = new Button("RSVP Accept");
		acceptInviteButton.setOnAction(event -> {
			Schedule selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				respondToInvitation(selected, AttendanceStatus.ACCEPTED);
			}
		});

		declineInviteButton = new Button("RSVP Decline");
		declineInviteButton.setOnAction(event -> {
			Schedule selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				respondToInvitation(selected, AttendanceStatus.DECLINED);
			}
		});

		remindAttendeesButton = new Button("Send Reminder");
		remindAttendeesButton.setOnAction(event -> {
			Schedule selected = bookingTable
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

		auditTable = new TableView<>();
		auditTable.setItems(auditItems);
		auditTable.setColumnResizePolicy(
			TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
		);
		bookingAuditPlaceholder = new Label(
			"Select a booking to view history."
		);
		auditTable.setPlaceholder(bookingAuditPlaceholder);
		auditTable.setStyle(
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

		auditTable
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
		auditTable.setPrefHeight(180);

		Button refresh = new Button("Refresh");
		refresh.setOnAction(event -> refresh());

		Button add = new Button("Create Schedule");
		add.setOnAction(event -> showBookingDialog(null));

		Button edit = new Button("Update Schedule");
		edit.setOnAction(event -> {
			Schedule selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				showBookingDialog(selected);
			}
		});

		Button delete = new Button("Cancel Schedule");
		delete.setOnAction(event -> {
			Schedule selected = bookingTable
				.getSelectionModel()
				.getSelectedItem();
			if (selected != null) {
				confirmDeleteSchedule(selected);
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

		Button importButton = new Button("Import Schedules");
		importButton.setOnAction(event -> handleImport());
		boolean canManageBookings = context
			.currentUser()
			.getRole()
			.canManageAllBookings();
		importButton.setDisable(!canManageBookings);

		boolean canCreate = canManageBookings;
		add.setDisable(!canCreate);

		boolean canModify = canManageBookings;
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

		HBox bookingActions = UIStyles.createActionRow(
			refresh,
			add,
			edit,
			delete,
			bulkCancelButton,
			exportCsv,
			exportXlsx,
			importButton
		);

		VBox bookingsCard = UIStyles.createCard(
			"Bookings",
			bookingTable,
			bookingActions
		);
		VBox.setVgrow(bookingTable, Priority.ALWAYS);

		VBox attendeesCard = UIStyles.createCard(
			"Attendees",
			attendeeTable,
			attendeeActions
		);
		VBox.setVgrow(attendeeTable, Priority.ALWAYS);

		VBox auditCard = UIStyles.createCard("Audit History", auditTable);
		VBox.setVgrow(auditTable, Priority.ALWAYS);

		VBox content = UIStyles.createPageContainer(
			bookingsCard,
			attendeesCard,
			auditCard
		);

		return UIStyles.wrapInScroll(content);
	}

	private void loadAudit(Schedule booking) {
		if (auditTable == null) {
			return;
		}
		bookingAuditPlaceholder.setText("Select a booking to view history.");
		if (booking == null) {
			auditItems.clear();
			return;
		}
		try {
			auditItems.setAll(
				context
					.schedulerSystem()
					.getAuditHistoryForSchedule(
						context.currentUser(),
						booking.getId()
					)
			);
			if (auditItems.isEmpty()) {
				bookingAuditPlaceholder.setText("No changes recorded yet.");
			}
		} catch (SecurityException ex) {
			auditItems.clear();
			bookingAuditPlaceholder.setText(
				"You do not have permission to view this history."
			);
		}
	}

	private void loadAttendees(Schedule booking) {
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
			List<AttendanceSnapshot> snapshots = context
				.schedulerSystem()
				.listScheduleAttendees(context.currentUser(), booking.getId());
			attendeeItems.setAll(snapshots);
			if (snapshots.isEmpty()) {
				attendeePlaceholder.setText("No attendees yet.");
			}
			snapshots
				.stream()
				.filter(snapshot ->
					snapshot
						.username()
						.equalsIgnoreCase(context.currentUser().getUsername())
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

	private void updateAttendeeButtons(Schedule booking) {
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

	private void showInviteDialog(Schedule booking) {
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

		javafx.scene.control.CheckBox autoAcceptBox =
			new javafx.scene.control.CheckBox(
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
		okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
			List<String> usernames = parseUsernames(usernamesArea.getText());
			if (usernames.isEmpty()) {
				errorLabel.setText("Enter at least one username.");
				event.consume();
				return;
			}
			try {
				context
					.schedulerSystem()
					.inviteAttendees(
						context.currentUser(),
						booking.getId(),
						usernames,
						autoAcceptBox.isSelected()
					);
				context.setStatus(
					"Invited attendees to booking " +
					scheduleDisplayName(booking)
				);
				context.coordinator().onBookingsChanged();
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void showReminderDialog(Schedule booking) {
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Send Reminder");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(ButtonType.OK, ButtonType.CANCEL);

		javafx.scene.control.CheckBox includePendingBox =
			new javafx.scene.control.CheckBox("Include pending attendees");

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
		okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
			try {
				context
					.schedulerSystem()
					.sendScheduleReminder(
						context.currentUser(),
						booking.getId(),
						includePendingBox.isSelected(),
						noteArea.getText()
					);
				context.setStatus(
					"Sent reminder for booking " + scheduleDisplayName(booking)
				);
				context.coordinator().onNotificationsChanged();
				errorLabel.setText("");
			} catch (RuntimeException ex) {
				errorLabel.setText(ex.getMessage());
				event.consume();
			}
		});

		dialog.showAndWait();
	}

	private void respondToInvitation(
		Schedule booking,
		AttendanceStatus status
	) {
		try {
			context
				.schedulerSystem()
				.respondToInvitation(
					context.currentUser(),
					booking.getId(),
					status
				);
			context.setStatus(
				"Updated RSVP to " +
				status.name().toLowerCase(Locale.ROOT) +
				" for booking " +
				scheduleDisplayName(booking)
			);
			context.coordinator().onBookingsChanged();
		} catch (RuntimeException ex) {
			context.showError("Unable to update RSVP", ex.getMessage());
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

	private boolean canManageAttendees(Schedule booking) {
		if (booking == null) {
			return false;
		}
		return (
			context.currentUser().getRole().canManageAllBookings() ||
			booking
				.getBookedBy()
				.equalsIgnoreCase(context.currentUser().getUsername())
		);
	}

	private boolean canRespondToInvitation(Schedule booking) {
		if (booking == null) {
			return false;
		}
		if (
			booking
				.getBookedBy()
				.equalsIgnoreCase(context.currentUser().getUsername())
		) {
			return false;
		}
		return currentUserIsAttendee;
	}

	private void handleBulkCancelBookings() {
		if (bookingTable == null) {
			return;
		}
		List<Schedule> selected = new ArrayList<>(
			bookingTable.getSelectionModel().getSelectedItems()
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
			info.setHeaderText("No bookings can be cancelled together.");
			info.setContentText(
				"Selected bookings require individual attention."
			);
			info.showAndWait();
			return;
		}
		Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
		confirm.setTitle("Cancel Schedules");
		confirm.setHeaderText(
			"Cancel " +
			eligible.size() +
			(eligible.size() == 1 ? " booking?" : " bookings?")
		);
		StringBuilder message = new StringBuilder();
		message
			.append("The following bookings will be cancelled:")
			.append(System.lineSeparator());
		appendSchedules(message, eligible);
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
						.map(Schedule::getId)
						.toList();
					try {
						BulkCancellationResult result = context
							.schedulerSystem()
							.cancelSchedules(context.currentUser(), ids);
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
						context.setStatus(status.toString());
						context.coordinator().onBookingsChanged();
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
						context.showError(
							"Unable to cancel bookings",
							ex.getMessage()
						);
					}
				}
			});
	}

	private boolean canBulkCancel(Schedule booking) {
		if (booking == null) {
			return false;
		}
		if (context.currentUser().getRole().canManageAllBookings()) {
			return true;
		}
		return booking.isOwnedBy(context.currentUser().getUsername());
	}

	private void updateBulkActions() {
		if (bulkCancelButton == null || bookingTable == null) {
			return;
		}
		if (!context.currentUser().getRole().canManageAllBookings()) {
			bulkCancelButton.setDisable(true);
			return;
		}
		boolean hasEligible = false;
		for (Schedule booking : bookingTable
			.getSelectionModel()
			.getSelectedItems()) {
			if (booking != null && canBulkCancel(booking)) {
				hasEligible = true;
				break;
			}
		}
		bulkCancelButton.setDisable(!hasEligible);
	}

	private void showBookingDialog(Schedule existing) {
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

		List<Room> rooms = context.schedulerSystem().listRooms();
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

		var grid = new javafx.scene.layout.GridPane();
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
			RecurrenceRule rule = existing.getRecurrenceRule();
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
		okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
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
						Schedule created = context
							.schedulerSystem()
							.createSchedule(
								context.currentUser(),
								form.room().getName(),
								form.firstDate(),
								form.startTime(),
								form.endTime(),
								form.recurrenceRule(),
								form.skippedDates()
							);
						context.setStatus(
							"Created booking " + scheduleDisplayName(created)
						);
					} else {
						context
							.schedulerSystem()
							.updateSchedule(
								context.currentUser(),
								existing.getId(),
								form.firstDate(),
								form.startTime(),
								form.endTime(),
								form.recurrenceRule(),
								form.skippedDates()
							);
						context.setStatus(
							"Updated booking " + scheduleDisplayName(existing)
						);
					}
					context.coordinator().onBookingsChanged();
				} catch (IllegalStateException conflict) {
					handleConflict(creating, existing, form, conflict);
				} catch (RuntimeException ex) {
					context.showError("Schedule error", ex.getMessage());
				}
			});
	}

	private void confirmDeleteSchedule(Schedule booking) {
		String displayName = scheduleDisplayName(booking);
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Cancel Schedule");
		alert.setHeaderText("Cancel booking " + displayName + "?");
		alert.setContentText(
			booking.getRoom().getName() + System.lineSeparator() + displayName
		);
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == ButtonType.OK) {
					try {
						context
							.schedulerSystem()
							.cancelSchedule(
								context.currentUser(),
								booking.getId()
							);
						context.setStatus("Cancelled booking " + displayName);
						context.coordinator().onBookingsChanged();
					} catch (RuntimeException ex) {
						context.showError(
							"Unable to cancel booking",
							ex.getMessage()
						);
					}
				}
			});
	}

	private void handleConflict(
		boolean creating,
		Schedule existing,
		ScheduleForm requested,
		IllegalStateException conflict
	) {
		LocalDateTime requestedStart = requested.firstOccurrenceStart();
		LocalDateTime requestedEnd = requested.firstOccurrenceEnd();
		List<Schedule> conflicts = context
			.schedulerSystem()
			.findConflicts(
				requested.room().getName(),
				List.of(new TimeSlot(requestedStart, requestedEnd)),
				creating ? null : existing.getId()
			);
		List<ConflictResolutionSuggestion> suggestions = new ArrayList<>(
			context
				.schedulerSystem()
				.suggestAlternatives(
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
		showResolutionDialog(
			creating,
			existing,
			requested,
			conflict.getMessage(),
			suggestions,
			conflicts
		);
	}

	private void showResolutionDialog(
		boolean creating,
		Schedule existing,
		ScheduleForm requested,
		String conflictMessage,
		List<ConflictResolutionSuggestion> suggestions,
		List<Schedule> conflicts
	) {
		boolean canOverwrite = context
			.schedulerSystem()
			.canOverwriteSchedules(context.currentUser(), conflicts);
		if (suggestions.isEmpty() && !canOverwrite) {
			context.showError(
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
			new javafx.scene.control.ListCell<>() {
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
		overwriteButton.addEventFilter(
			javafx.event.ActionEvent.ACTION,
			event -> {
				try {
					context
						.schedulerSystem()
						.overwriteSchedules(context.currentUser(), conflicts);
					applyOverwrite(creating, existing, requested);
					dialog.close();
				} catch (RuntimeException ex) {
					context.showError(
						"Unable to overwrite bookings",
						ex.getMessage()
					);
					event.consume();
				}
			}
		);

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
				Schedule created = context
					.schedulerSystem()
					.createSchedule(
						context.currentUser(),
						suggestion.roomName(),
						suggestion.start().toLocalDate(),
						suggestion.start().toLocalTime(),
						suggestion.end().toLocalTime(),
						requested.recurrenceRule(),
						requested.skippedDates()
					);
				context.setStatus(
					"Created booking " +
					scheduleDisplayName(created) +
					" via assistant"
				);
			} else if (existing != null) {
				context
					.schedulerSystem()
					.updateSchedule(
						context.currentUser(),
						existing.getId(),
						suggestion.start().toLocalDate(),
						suggestion.start().toLocalTime(),
						suggestion.end().toLocalTime(),
						requested.recurrenceRule(),
						requested.skippedDates()
					);
				context.setStatus(
					"Updated booking " +
					scheduleDisplayName(existing) +
					" via assistant"
				);
			}
			context.coordinator().onBookingsChanged();
		} catch (IllegalStateException retryConflict) {
			context.showError(
				"Unable to apply suggestion",
				retryConflict.getMessage()
			);
		} catch (RuntimeException ex) {
			context.showError("Unable to apply suggestion", ex.getMessage());
		}
	}

	private void applyOverwrite(
		boolean creating,
		Schedule existing,
		ScheduleForm requested
	) {
		try {
			if (creating) {
				Schedule created = context
					.schedulerSystem()
					.createSchedule(
						context.currentUser(),
						requested.room().getName(),
						requested.firstDate(),
						requested.startTime(),
						requested.endTime(),
						requested.recurrenceRule(),
						requested.skippedDates()
					);
				context.setStatus(
					"Created booking " +
					scheduleDisplayName(created) +
					" after overwriting"
				);
			} else if (existing != null) {
				context
					.schedulerSystem()
					.updateSchedule(
						context.currentUser(),
						existing.getId(),
						requested.firstDate(),
						requested.startTime(),
						requested.endTime(),
						requested.recurrenceRule(),
						requested.skippedDates()
					);
				context.setStatus(
					"Updated booking " +
					scheduleDisplayName(existing) +
					" after overwriting"
				);
			}
			context.coordinator().onBookingsChanged();
		} catch (RuntimeException ex) {
			context.showError("Unable to apply overwrite", ex.getMessage());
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

	private void handleExport(String extension, String description) {
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Export Schedules");
		chooser
			.getExtensionFilters()
			.setAll(
				new FileChooser.ExtensionFilter(description, "*" + extension)
			);
		File selected = chooser.showSaveDialog(context.primaryStage());
		if (selected == null) {
			return;
		}
		File target = ensureExtension(selected, extension);
		try {
			int count = context
				.schedulerSystem()
				.exportSchedules(context.currentUser(), target.toPath());
			context.setStatus(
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
			context.showError("Export Failed", ex.getMessage());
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
		File selected = chooser.showOpenDialog(context.primaryStage());
		if (selected == null) {
			return;
		}
		try {
			BulkImportResult result = context
				.schedulerSystem()
				.importSchedules(context.currentUser(), selected.toPath());
			context.coordinator().onBookingsChanged();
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
			context.setStatus(status.toString());
			showImportSummary(selected, result);
		} catch (IOException | RuntimeException ex) {
			context.showError("Import Failed", ex.getMessage());
		}
	}

	private void showImportSummary(File sourceFile, BulkImportResult result) {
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
		if (!result.createdSchedules().isEmpty()) {
			message.append("Created schedules:").append(System.lineSeparator());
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

	private String describeRecurrence(Schedule schedule) {
		RecurrenceRule rule = schedule.getRecurrenceRule();
		Locale locale = Locale.getDefault();
		String description = rule.describe(locale);
		StringBuilder builder = new StringBuilder(description);
		rule
			.until()
			.ifPresent(until -> builder.append(" until ").append(until));
		rule
			.occurrenceCount()
			.filter(count -> count > 0)
			.ifPresent(count ->
				builder
					.append(" (")
					.append(count)
					.append(count == 1 ? " time" : " times")
					.append(')')
			);
		int skipped = schedule.getSkippedDates().size();
		if (skipped > 0) {
			builder
				.append(" (")
				.append(skipped)
				.append(skipped == 1 ? " skip" : " skips")
				.append(')');
		}
		return builder.toString();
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

	private record ScheduleForm(
		Room room,
		LocalDate firstDate,
		LocalTime startTime,
		LocalTime endTime,
		RecurrenceRule recurrenceRule,
		List<LocalDate> skippedDates
	) {
		LocalDateTime firstOccurrenceStart() {
			return firstDate.atTime(startTime);
		}

		LocalDateTime firstOccurrenceEnd() {
			return firstDate.atTime(endTime);
		}
	}
}
