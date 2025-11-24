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
import scheduler.dao.CourseDAO;
import scheduler.model.Course;

public class CourseController {

	@FXML
	private TextField nameField;

	@FXML
	private TextField sizeField;

	@FXML
	private TextField durationField;

	@FXML
	private TableView<Course> courseTable;

	@FXML
	private TableColumn<Course, Integer> idColumn;

	@FXML
	private TableColumn<Course, String> nameColumn;

	@FXML
	private TableColumn<Course, Integer> sizeColumn;

	@FXML
	private TableColumn<Course, Integer> durationColumn;

	private final CourseDAO courseDAO = new CourseDAO();
	private final ObservableList<Course> courseList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
		idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
		nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
		sizeColumn.setCellValueFactory(new PropertyValueFactory<>("size"));
		durationColumn.setCellValueFactory(
			new PropertyValueFactory<>("durationMinutes")
		);

		courseTable.setItems(courseList);

		courseTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				if (newSelection != null) {
					nameField.setText(newSelection.getName());
					sizeField.setText(String.valueOf(newSelection.getSize()));
					durationField.setText(
						String.valueOf(newSelection.getDurationMinutes())
					);
				}
			});

		loadCourses();
	}

	private void loadCourses() {
		try {
			List<Course> list = courseDAO.findAll();
			courseList.setAll(list);
		} catch (SQLException e) {
			showAlert("Error loading courses", e.getMessage());
		}
	}

	@FXML
	void addCourse(ActionEvent event) {
		String name = nameField.getText();
		String sizeStr = sizeField.getText();
		String durationStr = durationField.getText();

		if (name.isEmpty() || sizeStr.isEmpty() || durationStr.isEmpty()) {
			showAlert("Validation Error", "Please fill in all fields.");
			return;
		}

		try {
			int size = Integer.parseInt(sizeStr);
			int duration = Integer.parseInt(durationStr);
			// Default color, no instructor, no room requirement for now
			String color =
				"#" + Integer.toHexString((int) (Math.random() * 0xFFFFFF));
			Course course = new Course(name, size, duration, color);
			courseDAO.insert(course);
			nameField.clear();
			sizeField.clear();
			durationField.setText("60");
			loadCourses();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Size and Duration must be numbers.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not add course: " + e.getMessage()
			);
		}
	}

	@FXML
	void deleteCourse(ActionEvent event) {
		Course selected = courseTable.getSelectionModel().getSelectedItem();
		if (selected != null) {
			try {
				courseDAO.delete(selected.getId());
				loadCourses();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not delete course: " + e.getMessage()
				);
			}
		} else {
			showAlert("Selection Error", "Please select a course to delete.");
		}
	}

	@FXML
	void updateCourse(ActionEvent event) {
		Course selected = courseTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			showAlert("Selection Error", "Please select a course to update.");
			return;
		}

		String name = nameField.getText();
		String sizeStr = sizeField.getText();
		String durationStr = durationField.getText();

		if (name.isEmpty() || sizeStr.isEmpty() || durationStr.isEmpty()) {
			showAlert("Validation Error", "Please fill in all fields.");
			return;
		}

		try {
			int size = Integer.parseInt(sizeStr);
			int duration = Integer.parseInt(durationStr);
			selected.setName(name);
			selected.setSize(size);
			selected.setDurationMinutes(duration);
			courseDAO.update(selected);
			clearFields(null);
			loadCourses();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Size and Duration must be numbers.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not update course: " + e.getMessage()
			);
		}
	}

	@FXML
	void clearFields(ActionEvent event) {
		nameField.clear();
		sizeField.clear();
		durationField.setText("60");
		courseTable.getSelectionModel().clearSelection();
	}

	private void showAlert(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}
}
