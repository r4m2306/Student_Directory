package scheduler.ui.sections;

import static scheduler.ui.ViewFormatters.DATE_TIME_FORMAT;
import static scheduler.ui.ViewFormatters.TIME_FORMAT;
import static scheduler.ui.ViewFormatters.bookingDisplayName;
import static scheduler.ui.ViewFormatters.formatBooking;
import static scheduler.ui.ViewFormatters.nullToEmpty;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import scheduler.Role;
import scheduler.model.AttendanceSnapshot;
import scheduler.model.AuditLogEntry;
import scheduler.model.Booking;
import scheduler.model.Booking.AttendanceStatus;
import scheduler.model.ConflictResolutionSuggestion;
import scheduler.model.Room;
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
	private TableView<Booking> bookingTable;
	private TableView<AttendanceSnapshot> attendeeTable;
	private TableView<AuditLogEntry> auditTable;
	private Label bookingAuditPlaceholder;
	private Label attendeePlaceholder;
	private Button bulkCancelButton;
	private Button inviteAttendeesButton;
	private Button remindAttendeesButton;
	private Button acceptInviteButton;
	private Button declineInviteButton;

	private final ObservableList<Booking> bookingItems =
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
			context.schedulerSystem().listBookings(context.currentUser())
		);
		if (bookingTable != null) {
			Booking selected = bookingTable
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
			.addListener((obs, old, current) -> {
				loadAudit(current);
				loadAttendees(current);
			});
		bookingTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Booking>) change -> updateBulkActions()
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
		importButton.setDisable(context.currentUser().getRole() == Role.GUEST);

		boolean canCreate = context.currentUser().getRole() != Role.GUEST;
		add.setDisable(!canCreate);

		boolean canModify = context.currentUser().getRole() != Role.GUEST;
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

	private void loadAudit(Booking booking) {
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
					.getAuditHistoryForBooking(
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
			List<AttendanceSnapshot> snapshots = context
				.schedulerSystem()
				.listBookingAttendees(context.currentUser(), booking.getId());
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
					bookingDisplayName(booking)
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

	private void showReminderDialog(Booking booking) {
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
					.sendBookingReminder(
						context.currentUser(),
						booking.getId(),
						includePendingBox.isSelected(),
						noteArea.getText()
					);
				context.setStatus(
					"Sent reminder for booking " + bookingDisplayName(booking)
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

	private void respondToInvitation(Booking booking, AttendanceStatus status) {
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
				bookingDisplayName(booking)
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

	private boolean canManageAttendees(Booking booking) {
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

	private boolean canRespondToInvitation(Booking booking) {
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
						BulkCancellationResult result = context
							.schedulerSystem()
							.cancelBookings(context.currentUser(), ids);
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
						context.showError(
							"Unable to cancel bookings",
							ex.getMessage()
						);
					}
				}
			});
	}

	private boolean canBulkCancel(Booking booking) {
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
		if (context.currentUser().getRole() == Role.GUEST) {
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
			FXCollections.observableArrayList(
				context.schedulerSystem().listRooms()
			)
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

		var grid = new javafx.scene.layout.GridPane();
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
		okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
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
				LocalTime startT = LocalTime.parse(
					startTime.getText(),
					TIME_FORMAT
				);
				LocalTime endT = LocalTime.parse(
					endTime.getText(),
					TIME_FORMAT
				);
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
						Booking created = context
							.schedulerSystem()
							.createBooking(
								context.currentUser(),
								form.room().getName(),
								form.start(),
								form.end()
							);
						context.setStatus(
							"Created booking " + bookingDisplayName(created)
						);
					} else {
						context
							.schedulerSystem()
							.updateBooking(
								context.currentUser(),
								existing.getId(),
								form.start(),
								form.end()
							);
						context.setStatus(
							"Updated booking " + bookingDisplayName(existing)
						);
					}
					context.coordinator().onBookingsChanged();
				} catch (IllegalStateException conflict) {
					handleConflict(creating, existing, form, conflict);
				} catch (RuntimeException ex) {
					context.showError("Booking error", ex.getMessage());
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
						context
							.schedulerSystem()
							.cancelBooking(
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
		Booking existing,
		BookingForm requested,
		IllegalStateException conflict
	) {
		List<Booking> conflicts = context
			.schedulerSystem()
			.findConflicts(
				requested.room().getName(),
				List.of(new TimeSlot(requested.start(), requested.end())),
				creating ? null : existing.getId()
			);
		List<ConflictResolutionSuggestion> suggestions = new ArrayList<>(
			context
				.schedulerSystem()
				.suggestAlternatives(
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
		Booking existing,
		BookingForm requested,
		String conflictMessage,
		List<ConflictResolutionSuggestion> suggestions,
		List<Booking> conflicts
	) {
		boolean canOverwrite = context
			.schedulerSystem()
			.canOverwriteBookings(context.currentUser(), conflicts);
		if (suggestions.isEmpty() && !canOverwrite) {
			context.showError(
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
						.overwriteBookings(context.currentUser(), conflicts);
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
				Booking created = context
					.schedulerSystem()
					.createBooking(
						context.currentUser(),
						suggestion.roomName(),
						suggestion.start(),
						suggestion.end()
					);
				context.setStatus(
					"Created booking " +
					bookingDisplayName(created) +
					" via assistant"
				);
			} else if (existing != null) {
				context
					.schedulerSystem()
					.updateBooking(
						context.currentUser(),
						existing.getId(),
						suggestion.start(),
						suggestion.end()
					);
				context.setStatus(
					"Updated booking " +
					bookingDisplayName(existing) +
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
		Booking existing,
		BookingForm requested
	) {
		try {
			if (creating) {
				Booking created = context
					.schedulerSystem()
					.createBooking(
						context.currentUser(),
						requested.room().getName(),
						requested.start(),
						requested.end()
					);
				context.setStatus(
					"Created booking " +
					bookingDisplayName(created) +
					" after overwriting"
				);
			} else if (existing != null) {
				context
					.schedulerSystem()
					.updateBooking(
						context.currentUser(),
						existing.getId(),
						requested.start(),
						requested.end()
					);
				context.setStatus(
					"Updated booking " +
					bookingDisplayName(existing) +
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
		chooser.setTitle("Export Bookings");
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
				.exportBookings(context.currentUser(), target.toPath());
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
		File selected = chooser.showOpenDialog(context.primaryStage());
		if (selected == null) {
			return;
		}
		try {
			BulkImportResult result = context
				.schedulerSystem()
				.importBookings(context.currentUser(), selected.toPath());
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

	private record BookingForm(
		Room room,
		LocalDateTime start,
		LocalDateTime end
	) {}
}
