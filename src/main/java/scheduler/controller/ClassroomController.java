package scheduler.controller;

import java.sql.SQLException;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import scheduler.dao.ClassroomDAO;
import scheduler.model.Classroom;

public class ClassroomController {

	@FXML
	private TextField nameField;

	@FXML
	private TextField roomTypeField;

	@FXML
	private TextField capacityField;

	@FXML
	private TextField buildingField;

	@FXML
	private TextField statusField;

	@FXML
	private TextField utilizationField;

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

	private final ClassroomDAO classroomDAO = new ClassroomDAO();
	private final ObservableList<Classroom> classroomList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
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
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				if (newSelection != null) {
					nameField.setText(newSelection.getName());
					roomTypeField.setText(newSelection.getRoomType());
					capacityField.setText(
						String.valueOf(newSelection.getCapacity())
					);
					buildingField.setText(newSelection.getBuilding());
					statusField.setText(newSelection.getStatus());
					utilizationField.setText(newSelection.getUtilization());
				}
			});

		loadClassrooms();
	}

	private void loadClassrooms() {
		try {
			List<Classroom> list = classroomDAO.findAll();
			classroomList.setAll(list);
		} catch (SQLException e) {
			showAlert("Error loading classrooms", e.getMessage());
		}
	}

	@FXML
	void addClassroom(ActionEvent event) {
		String name = nameField.getText();
		String roomType = roomTypeField.getText();
		String capacityStr = capacityField.getText();
		String building = buildingField.getText();
		String status = statusField.getText();
		String utilization = utilizationField.getText();

		if (name.isEmpty() || roomType.isEmpty() || capacityStr.isEmpty()) {
			showAlert("Validation Error", "Please fill in all fields.");
			return;
		}

		try {
			int capacity = Integer.parseInt(capacityStr);
			Classroom classroom = new Classroom(name, capacity, roomType, building, status, utilization);
			classroomDAO.insert(classroom);
			clearFields(null);
			loadClassrooms();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Capacity must be a number.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not add classroom: " + e.getMessage()
			);
		}
	}

	@FXML
	void deleteClassroom(ActionEvent event) {
		Classroom selected = classroomTable
			.getSelectionModel()
			.getSelectedItem();
		if (selected != null) {
			try {
				classroomDAO.delete(selected.getId());
				loadClassrooms();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not delete classroom: " + e.getMessage()
				);
			}
		} else {
			showAlert(
				"Selection Error",
				"Please select a classroom to delete."
			);
		}
	}

	@FXML
	void updateClassroom(ActionEvent event) {
		Classroom selected = classroomTable
			.getSelectionModel()
			.getSelectedItem();
		if (selected == null) {
			showAlert(
				"Selection Error",
				"Please select a classroom to update."
			);
			return;
		}

		String name = nameField.getText();
		String roomType = roomTypeField.getText();
		String capacityStr = capacityField.getText();
		String building = buildingField.getText();
		String status = statusField.getText();
		String utilization = utilizationField.getText();

		if (name.isEmpty() || roomType.isEmpty() || capacityStr.isEmpty()) {
			showAlert("Validation Error", "Please fill in all fields.");
			return;
		}

		try {
			int capacity = Integer.parseInt(capacityStr);
			selected.setName(name);
			selected.setRoomType(roomType);
			selected.setCapacity(capacity);
			selected.setBuilding(building);
			selected.setStatus(status);
			selected.setUtilization(utilization);
			classroomDAO.update(selected);
			clearFields(null);
			loadClassrooms();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Capacity must be a number.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not update classroom: " + e.getMessage()
			);
		}
	}

	@FXML
	void clearFields(ActionEvent event) {
		nameField.clear();
		roomTypeField.clear();
		capacityField.clear();
		buildingField.clear();
		statusField.clear();
		utilizationField.clear();
		classroomTable.getSelectionModel().clearSelection();
	}

	private void showAlert(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}
}
