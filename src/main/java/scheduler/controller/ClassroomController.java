package scheduler.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import scheduler.dao.ClassroomDAO;
import scheduler.model.Classroom;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.DialogUtils;

public class ClassroomController {

	@FXML
	private TableView<Classroom> classroomTable;

	@FXML
	private TableColumn<Classroom, Integer> idColumn;

	@FXML
	private TableColumn<Classroom, String> nameColumn;

	@FXML
	private TableColumn<Classroom, String> roomTypeColumn;

	@FXML
	private TableColumn<Classroom, Integer> capacityColumn;

	@FXML
	private TableColumn<Classroom, String> buildingColumn;

	@FXML
	private TableColumn<Classroom, String> statusColumn;

	@FXML
	private TableColumn<Classroom, String> utilizationColumn;

	@FXML
	private Button addButton;

	@FXML
	private Button updateButton;

	@FXML
	private Button deleteButton;

	@FXML
	private Button importButton;

	@FXML
	private Button exportButton;

	private final ClassroomDAO classroomDAO = new ClassroomDAO();
	private final scheduler.service.DataExchangeService dataExchangeService = new scheduler.service.DataExchangeService();
	private final ObservableList<Classroom> classroomList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
		// Set icons using the lightweight SVG loader
		scheduler.util.IconUtils.setToolbarIcon(addButton, "add", "Add");
		scheduler.util.IconUtils.setToolbarIcon(updateButton, "edit", "Edit");
		scheduler.util.IconUtils.setToolbarIcon(
			deleteButton,
			"delete",
			"Delete"
		);
		scheduler.util.IconUtils.setToolbarIcon(importButton, "import", "Import");
		scheduler.util.IconUtils.setToolbarIcon(exportButton, "export", "Export");

		idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
		nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
		roomTypeColumn.setCellValueFactory(
			new PropertyValueFactory<>("roomType")
		);
		capacityColumn.setCellValueFactory(
			new PropertyValueFactory<>("capacity")
		);
		buildingColumn.setCellValueFactory(
			new PropertyValueFactory<>("building")
		);
		statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));
		utilizationColumn.setCellValueFactory(
			new PropertyValueFactory<>("utilization")
		);

		classroomTable.setItems(classroomList);
		classroomTable
			.getSelectionModel()
			.setSelectionMode(SelectionMode.MULTIPLE);
		classroomTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Classroom>) change -> updateToolbarState()
			);

		configurePermissions();
		updateToolbarState();

		loadClassrooms();
	}

	private void configurePermissions() {
		SessionManager session = SessionManager.getInstance();
		addButton.setVisible(session.hasPermission(Permissions.CLASSROOM_ADD));
		addButton.setManaged(session.hasPermission(Permissions.CLASSROOM_ADD));
		updateButton.setVisible(
			session.hasPermission(Permissions.CLASSROOM_EDIT)
		);
		updateButton.setManaged(
			session.hasPermission(Permissions.CLASSROOM_EDIT)
		);
		deleteButton.setVisible(
			session.hasPermission(Permissions.CLASSROOM_DELETE)
		);
		deleteButton.setManaged(
			session.hasPermission(Permissions.CLASSROOM_DELETE)
		);
	}

	private void loadClassrooms() {
		try {
			List<Classroom> list = classroomDAO.findAll();
			classroomList.setAll(list);
			classroomTable.getSelectionModel().clearSelection();
			
			// Check if we should select a specific classroom (from navigation)
			Integer selectedId = SessionManager.getInstance().consumeSelectedClassroomId();
			if (selectedId != null) {
				int targetId = selectedId.intValue();
				for (Classroom classroom : classroomList) {
					if (classroom.getId() == targetId) {
						classroomTable.getSelectionModel().select(classroom);
						classroomTable.scrollTo(classroom);
						break;
					}
				}
			}
			
			updateToolbarState();
		} catch (SQLException e) {
			showAlert("Error loading classrooms", e.getMessage());
		}
	}

	@FXML
	void addClassroom(ActionEvent event) {
		openClassroomDialog(FormMode.ADD, null).ifPresent(data -> {
			try {
				Classroom classroom = new Classroom(
					data.name,
					data.capacity,
					data.roomType,
					data.building,
					data.status,
					data.utilization
				);
				classroomDAO.insert(classroom);
				loadClassrooms();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not add classroom: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void deleteClassroom(ActionEvent event) {
		List<Classroom> selected = new ArrayList<>(
			classroomTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}
		if (!DialogUtils.confirmBulkDelete("classroom", selected.size())) {
			return;
		}
		try {
			for (Classroom classroom : selected) {
				classroomDAO.delete(classroom.getId());
			}
			loadClassrooms();
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not delete classroom: " + e.getMessage()
			);
		}
	}

	@FXML
	void updateClassroom(ActionEvent event) {
		Classroom selected = classroomTable
			.getSelectionModel()
			.getSelectedItem();
		if (selected == null) {
			return;
		}
		openClassroomDialog(FormMode.EDIT, selected).ifPresent(data -> {
			try {
				selected.setName(data.name);
				selected.setRoomType(data.roomType);
				selected.setCapacity(data.capacity);
				selected.setBuilding(data.building);
				selected.setStatus(data.status);
				selected.setUtilization(data.utilization);
				classroomDAO.update(selected);
				loadClassrooms();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not update classroom: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void handleImport(ActionEvent event) {
		javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
		fileChooser.setTitle("Import Classrooms");
		fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("JSON Files", "*.json"));
		java.io.File file = fileChooser.showOpenDialog(classroomTable.getScene().getWindow());
		if (file != null) {
			try {
				dataExchangeService.importClassrooms(file);
				loadClassrooms();
				DialogUtils.showInfo("Import Successful", "Classrooms imported successfully.");
			} catch (Exception e) {
				showAlert("Import Error", "Failed to import classrooms: " + e.getMessage());
			}
		}
	}

	@FXML
	void handleExport(ActionEvent event) {
		javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
		fileChooser.setTitle("Export Classrooms");
		fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("JSON Files", "*.json"));
		fileChooser.setInitialFileName("classrooms.json");
		java.io.File file = fileChooser.showSaveDialog(classroomTable.getScene().getWindow());
		if (file != null) {
			try {
				List<Classroom> selected = classroomTable.getSelectionModel().getSelectedItems();
				if (selected.isEmpty()) {
					dataExchangeService.exportClassrooms(file, classroomList);
				} else {
					dataExchangeService.exportClassrooms(file, selected);
				}
				DialogUtils.showInfo("Export Successful", "Classrooms exported successfully.");
			} catch (Exception e) {
				showAlert("Export Error", "Failed to export classrooms: " + e.getMessage());
			}
		}
	}

	private void showAlert(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}

	private void updateToolbarState() {
		int count = classroomTable
			.getSelectionModel()
			.getSelectedItems()
			.size();
		if (updateButton != null) {
			updateButton.setDisable(count != 1);
		}
		if (deleteButton != null) {
			deleteButton.setDisable(count == 0);
		}
	}

	private Optional<ClassroomFormData> openClassroomDialog(
		FormMode mode,
		Classroom existing
	) {
		Dialog<ClassroomFormData> dialog = new Dialog<>();
		dialog.setTitle(
			mode == FormMode.ADD ? "Add Classroom" : "Edit Classroom"
		);
		dialog.setHeaderText(null);
		if (classroomTable.getScene() != null) {
			dialog.initOwner(classroomTable.getScene().getWindow());
		}
		ButtonType submitButtonType = new ButtonType(
			mode == FormMode.ADD ? "Add" : "Update",
			ButtonData.OK_DONE
		);
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(submitButtonType, ButtonType.CANCEL);

		TextField nameField = new TextField();
		nameField.setPromptText("Room Name");
		TextField roomTypeField = new TextField();
		roomTypeField.setPromptText("Room Type");
		TextField capacityField = new TextField();
		capacityField.setPromptText("Capacity");
		TextField buildingField = new TextField();
		buildingField.setPromptText("Building");
		TextField statusField = new TextField();
		statusField.setPromptText("Status");
		TextField utilizationField = new TextField();
		utilizationField.setPromptText("Utilization");

		if (existing != null) {
			nameField.setText(existing.getName());
			roomTypeField.setText(existing.getRoomType());
			capacityField.setText(String.valueOf(existing.getCapacity()));
			buildingField.setText(existing.getBuilding());
			statusField.setText(existing.getStatus());
			utilizationField.setText(existing.getUtilization());
		}

		GridPane grid = new GridPane();
		grid.setHgap(12);
		grid.setVgap(12);
		grid.setPadding(new Insets(10, 10, 10, 10));
		grid.addRow(0, new javafx.scene.control.Label("Name"), nameField);
		grid.addRow(
			1,
			new javafx.scene.control.Label("Room Type"),
			roomTypeField
		);
		grid.addRow(
			2,
			new javafx.scene.control.Label("Capacity"),
			capacityField
		);
		grid.addRow(
			3,
			new javafx.scene.control.Label("Building"),
			buildingField
		);
		grid.addRow(4, new javafx.scene.control.Label("Status"), statusField);
		grid.addRow(
			5,
			new javafx.scene.control.Label("Utilization"),
			utilizationField
		);
		dialog.getDialogPane().setContent(grid);

		Node submitButton = dialog
			.getDialogPane()
			.lookupButton(submitButtonType);
		submitButton
			.disableProperty()
			.bind(
				nameField
					.textProperty()
					.isEmpty()
					.or(roomTypeField.textProperty().isEmpty())
					.or(capacityField.textProperty().isEmpty())
			);

		submitButton.addEventFilter(ActionEvent.ACTION, evt -> {
			if (!isInteger(capacityField.getText())) {
				showAlert("Validation Error", "Capacity must be a number.");
				evt.consume();
			}
		});

		dialog.setResultConverter(dialogButton -> {
			if (dialogButton == submitButtonType) {
				int capacity = Integer.parseInt(capacityField.getText().trim());
				return new ClassroomFormData(
					nameField.getText().trim(),
					roomTypeField.getText().trim(),
					capacity,
					buildingField.getText().trim(),
					statusField.getText().trim(),
					utilizationField.getText().trim()
				);
			}
			return null;
		});

		return dialog.showAndWait();
	}

	private boolean isInteger(String value) {
		try {
			Integer.parseInt(value.trim());
			return true;
		} catch (NumberFormatException ex) {
			return false;
		}
	}

	private enum FormMode {
		ADD,
		EDIT,
	}

	private record ClassroomFormData(
		String name,
		String roomType,
		int capacity,
		String building,
		String status,
		String utilization
	) {}
}
