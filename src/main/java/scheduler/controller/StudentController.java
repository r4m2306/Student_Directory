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
import scheduler.dao.StudentDAO;
import scheduler.model.Student;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.DialogUtils;

public class StudentController {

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

	@FXML
	private Button addButton;

	@FXML
	private Button updateButton;

	@FXML
	private Button deleteButton;

	private final StudentDAO studentDAO = new StudentDAO();
	private final ObservableList<Student> studentList =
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
			.setSelectionMode(SelectionMode.MULTIPLE);
		studentTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Student>) change -> updateToolbarState()
			);

		configurePermissions();
		updateToolbarState();

		loadStudents();
	}

	private void configurePermissions() {
		SessionManager session = SessionManager.getInstance();
		addButton.setVisible(session.hasPermission(Permissions.STUDENT_ADD));
		addButton.setManaged(session.hasPermission(Permissions.STUDENT_ADD));
		updateButton.setVisible(
			session.hasPermission(Permissions.STUDENT_EDIT)
		);
		updateButton.setManaged(
			session.hasPermission(Permissions.STUDENT_EDIT)
		);
		deleteButton.setVisible(
			session.hasPermission(Permissions.STUDENT_DELETE)
		);
		deleteButton.setManaged(
			session.hasPermission(Permissions.STUDENT_DELETE)
		);
	}

	private void loadStudents() {
		try {
			List<Student> list = studentDAO.findAll();
			studentList.setAll(list);
			studentTable.getSelectionModel().clearSelection();
			updateToolbarState();
		} catch (SQLException e) {
			showAlert("Error loading students", e.getMessage());
		}
	}

	@FXML
	void addStudent(ActionEvent event) {
		openStudentDialog(FormMode.ADD, null).ifPresent(data -> {
			try {
				Student student = new Student(
					data.studentId,
					data.name,
					data.yearLevel,
					data.sectionId
				);
				studentDAO.insert(student);
				loadStudents();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not add student: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void deleteStudent(ActionEvent event) {
		List<Student> selected = new ArrayList<>(
			studentTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}
		if (!DialogUtils.confirmBulkDelete("student", selected.size())) {
			return;
		}
		try {
			for (Student student : selected) {
				studentDAO.delete(student.getId());
			}
			loadStudents();
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not delete student: " + e.getMessage()
			);
		}
	}

	@FXML
	void updateStudent(ActionEvent event) {
		Student selected = studentTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			return;
		}
		openStudentDialog(FormMode.EDIT, selected).ifPresent(data -> {
			try {
				selected.setStudentId(data.studentId);
				selected.setName(data.name);
				selected.setYearLevel(data.yearLevel);
				selected.setSectionId(data.sectionId);
				studentDAO.update(selected);
				loadStudents();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not update student: " + e.getMessage()
				);
			}
		});
	}

	private void showAlert(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}

	private void updateToolbarState() {
		int count = studentTable.getSelectionModel().getSelectedItems().size();
		if (updateButton != null) {
			updateButton.setDisable(count != 1);
		}
		if (deleteButton != null) {
			deleteButton.setDisable(count == 0);
		}
	}

	private Optional<StudentFormData> openStudentDialog(
		FormMode mode,
		Student existing
	) {
		Dialog<StudentFormData> dialog = new Dialog<>();
		dialog.setTitle(mode == FormMode.ADD ? "Add Student" : "Edit Student");
		dialog.setHeaderText(null);
		if (studentTable.getScene() != null) {
			dialog.initOwner(studentTable.getScene().getWindow());
		}
		ButtonType submitButtonType = new ButtonType(
			mode == FormMode.ADD ? "Add" : "Update",
			ButtonData.OK_DONE
		);
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(submitButtonType, ButtonType.CANCEL);

		TextField studentIdField = new TextField();
		studentIdField.setPromptText("Student ID");
		TextField nameField = new TextField();
		nameField.setPromptText("Name");
		TextField yearLevelField = new TextField();
		yearLevelField.setPromptText("Year Level");
		TextField sectionIdField = new TextField();
		sectionIdField.setPromptText("Section ID (Optional)");

		if (existing != null) {
			studentIdField.setText(existing.getStudentId());
			nameField.setText(existing.getName());
			yearLevelField.setText(existing.getYearLevel());
			sectionIdField.setText(String.valueOf(existing.getSectionId()));
		}

		GridPane grid = new GridPane();
		grid.setHgap(12);
		grid.setVgap(12);
		grid.setPadding(new Insets(10, 10, 10, 10));
		grid.addRow(
			0,
			new javafx.scene.control.Label("Student ID"),
			studentIdField
		);
		grid.addRow(1, new javafx.scene.control.Label("Name"), nameField);
		grid.addRow(
			2,
			new javafx.scene.control.Label("Year Level"),
			yearLevelField
		);
		grid.addRow(
			3,
			new javafx.scene.control.Label("Section ID"),
			sectionIdField
		);
		dialog.getDialogPane().setContent(grid);

		Node submitButton = dialog
			.getDialogPane()
			.lookupButton(submitButtonType);
		submitButton
			.disableProperty()
			.bind(
				studentIdField
					.textProperty()
					.isEmpty()
					.or(nameField.textProperty().isEmpty())
			);

		submitButton.addEventFilter(ActionEvent.ACTION, evt -> {
			if (
				!sectionIdField.getText().trim().isEmpty() &&
				!isInteger(sectionIdField.getText())
			) {
				showAlert("Validation Error", "Section ID must be a number.");
				evt.consume();
			}
		});

		dialog.setResultConverter(dialogButton -> {
			if (dialogButton == submitButtonType) {
				int sectionId = 0;
				String sectionText = sectionIdField.getText().trim();
				if (!sectionText.isEmpty()) {
					sectionId = Integer.parseInt(sectionText);
				}
				return new StudentFormData(
					studentIdField.getText().trim(),
					nameField.getText().trim(),
					yearLevelField.getText().trim(),
					sectionId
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

	private record StudentFormData(
		String studentId,
		String name,
		String yearLevel,
		int sectionId
	) {}
}
