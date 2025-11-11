package scheduler.ui.sections;

import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import scheduler.model.Room;
import scheduler.ui.UIStyles;

/**
 * Manages the rooms table and related CRUD operations.
 */
public final class RoomsSection implements MainViewSection {

	private final SectionContext context;

	private TableView<Room> table;
	private Parent root;
	private final ObservableList<Room> roomItems =
		FXCollections.observableArrayList();

	public RoomsSection(SectionContext context) {
		this.context = context;
	}

	@Override
	public Parent getView() {
		if (root == null) {
			root = buildView();
			refreshRooms();
		}
		return root;
	}

	@Override
	public void onShow() {
		refreshRooms();
	}

	public void refreshRooms() {
		roomItems.setAll(context.schedulerSystem().listRooms());
	}

	private Parent buildView() {
		table = new TableView<>();
		table.setItems(roomItems);
		table.setColumnResizePolicy(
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

		table.getColumns().setAll(List.of(nameCol, capacityCol, descCol));
		table.setStyle(
			"-fx-background-color: transparent; -fx-border-color: transparent;"
		);

		Button refresh = new Button("Refresh");
		refresh.setOnAction(event -> refreshRooms());

		Button add = new Button("Add Room");
		add.setOnAction(event -> showRoomDialog(null));

		Button edit = new Button("Edit Room");
		edit.setOnAction(event -> {
			Room selected = table.getSelectionModel().getSelectedItem();
			if (selected != null) {
				showRoomDialog(selected);
			}
		});

		Button delete = new Button("Delete Room");
		delete.setOnAction(event -> {
			Room selected = table.getSelectionModel().getSelectedItem();
			if (selected != null) {
				confirmDeleteRoom(selected);
			}
		});

		boolean canManageRooms = context
			.currentUser()
			.getRole()
			.canManageRooms();
		add.setDisable(!canManageRooms);
		if (canManageRooms) {
			edit
				.disableProperty()
				.bind(
					table.getSelectionModel().selectedItemProperty().isNull()
				);
			delete
				.disableProperty()
				.bind(
					table.getSelectionModel().selectedItemProperty().isNull()
				);
		} else {
			edit.setDisable(true);
			delete.setDisable(true);
		}

		HBox actionRow = UIStyles.createActionRow(refresh, add, edit, delete);
		HBox.setHgrow(actionRow, Priority.NEVER);

		VBox roomsCard = UIStyles.createCard("Rooms", table, actionRow);
		VBox.setVgrow(table, Priority.ALWAYS);

		VBox content = UIStyles.createPageContainer(roomsCard);

		return UIStyles.wrapInScroll(content);
	}

	private void showRoomDialog(Room existing) {
		boolean creating = existing == null;
		Dialog<Void> dialog = new Dialog<>();
		dialog.setTitle(creating ? "Add Room" : "Edit Room");
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(
				javafx.scene.control.ButtonType.OK,
				javafx.scene.control.ButtonType.CANCEL
			);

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

		var grid = new javafx.scene.layout.GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.addRow(0, new Label("Name"), nameField);
		grid.addRow(1, new Label("Capacity"), capacityField);
		grid.addRow(2, new Label("Description"), descriptionField);
		grid.add(errorLabel, 0, 3, 2, 1);
		dialog.getDialogPane().setContent(grid);

		Button okButton = (Button) dialog
			.getDialogPane()
			.lookupButton(javafx.scene.control.ButtonType.OK);
		okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
			try {
				String name = nameField.getText().trim();
				if (name.isEmpty()) {
					throw new IllegalArgumentException("Name is required");
				}
				int capacity = Integer.parseInt(capacityField.getText().trim());
				String description = descriptionField.getText().trim();
				if (creating) {
					context
						.schedulerSystem()
						.createRoom(
							context.currentUser(),
							name,
							capacity,
							description
						);
					context.setStatus("Created room " + name);
				} else {
					context
						.schedulerSystem()
						.updateRoom(
							context.currentUser(),
							name,
							capacity,
							description
						);
					context.setStatus("Updated room " + name);
				}
				refreshRooms();
				context.coordinator().onRoomsChanged();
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
		var alert = new javafx.scene.control.Alert(
			javafx.scene.control.Alert.AlertType.CONFIRMATION
		);
		alert.setTitle("Delete Room");
		alert.setHeaderText("Delete room " + room.getName() + "?");
		alert.setContentText("This action cannot be undone.");
		alert
			.showAndWait()
			.ifPresent(response -> {
				if (response == javafx.scene.control.ButtonType.OK) {
					try {
						context
							.schedulerSystem()
							.deleteRoom(context.currentUser(), room.getName());
						context.setStatus("Deleted room " + room.getName());
						refreshRooms();
						context.coordinator().onRoomsChanged();
					} catch (RuntimeException ex) {
						context.showError(
							"Unable to delete room",
							ex.getMessage()
						);
					}
				}
			});
	}
}
