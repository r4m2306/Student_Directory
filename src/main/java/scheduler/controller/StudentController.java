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
import scheduler.dao.StudentDAO;
import scheduler.model.Student;

public class StudentController {

	@FXML
	private TextField studentIdField;

	@FXML
	private TextField nameField;

	@FXML
	private TextField yearLevelField;

	@FXML
	private TextField sectionIdField;

	@FXML
	private TableView<Student> studentTable;

	@FXML
	private TableColumn<Student, Integer> idColumn;

	@FXML
	private TableColumn<Student, String> studentIdColumn;

	@FXML
	private TableColumn<Student, String> nameColumn;

	@FXML
	private TableColumn<Student, String> yearLevelColumn;

	@FXML
	private TableColumn<Student, Integer> sectionIdColumn;

	private final StudentDAO studentDAO = new StudentDAO();
	private final ObservableList<Student> studentList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
		idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
		studentIdColumn.setCellValueFactory(
			new PropertyValueFactory<>("studentId")
		);
		nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
		yearLevelColumn.setCellValueFactory(
			new PropertyValueFactory<>("yearLevel")
		);
		sectionIdColumn.setCellValueFactory(
			new PropertyValueFactory<>("sectionId")
		);

		studentTable.setItems(studentList);

		studentTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				if (newSelection != null) {
					studentIdField.setText(newSelection.getStudentId());
					nameField.setText(newSelection.getName());
					yearLevelField.setText(newSelection.getYearLevel());
					sectionIdField.setText(
						String.valueOf(newSelection.getSectionId())
					);
				}
			});

		loadStudents();
	}

	private void loadStudents() {
		try {
			List<Student> list = studentDAO.findAll();
			studentList.setAll(list);
		} catch (SQLException e) {
			showAlert("Error loading students", e.getMessage());
		}
	}

	@FXML
	void addStudent(ActionEvent event) {
		String studentId = studentIdField.getText();
		String name = nameField.getText();
		String yearLevel = yearLevelField.getText();
		String sectionIdStr = sectionIdField.getText();

		if (studentId.isEmpty() || name.isEmpty()) {
			showAlert("Validation Error", "Student ID and Name are required.");
			return;
		}

		try {
			int sectionId = 0;
			if (sectionIdStr != null && !sectionIdStr.isEmpty()) {
				sectionId = Integer.parseInt(sectionIdStr);
			}

			Student student = new Student(
				studentId,
				name,
				yearLevel,
				sectionId
			);
			studentDAO.insert(student);
			clearFields(null);
			loadStudents();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Section ID must be a number.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not add student: " + e.getMessage()
			);
		}
	}

	@FXML
	void deleteStudent(ActionEvent event) {
		Student selected = studentTable.getSelectionModel().getSelectedItem();
		if (selected != null) {
			try {
				studentDAO.delete(selected.getId());
				loadStudents();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not delete student: " + e.getMessage()
				);
			}
		} else {
			showAlert("Selection Error", "Please select a student to delete.");
		}
	}

	@FXML
	void updateStudent(ActionEvent event) {
		Student selected = studentTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			showAlert("Selection Error", "Please select a student to update.");
			return;
		}

		String studentId = studentIdField.getText();
		String name = nameField.getText();
		String yearLevel = yearLevelField.getText();
		String sectionIdStr = sectionIdField.getText();

		if (studentId.isEmpty() || name.isEmpty()) {
			showAlert("Validation Error", "Student ID and Name are required.");
			return;
		}

		try {
			int sectionId = 0;
			if (sectionIdStr != null && !sectionIdStr.isEmpty()) {
				sectionId = Integer.parseInt(sectionIdStr);
			}

			selected.setStudentId(studentId);
			selected.setName(name);
			selected.setYearLevel(yearLevel);
			selected.setSectionId(sectionId);
			studentDAO.update(selected);
			clearFields(null);
			loadStudents();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Section ID must be a number.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not update student: " + e.getMessage()
			);
		}
	}

	@FXML
	void clearFields(ActionEvent event) {
		studentIdField.clear();
		nameField.clear();
		yearLevelField.clear();
		sectionIdField.clear();
		studentTable.getSelectionModel().clearSelection();
	}

	private void showAlert(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}
}
