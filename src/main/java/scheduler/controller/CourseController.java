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
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;
import javafx.scene.paint.Color;
import scheduler.dao.CourseDAO;
import scheduler.dao.UserDAO;
import scheduler.model.Course;
import scheduler.model.User;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.DialogUtils;

public class CourseController {

	@FXML
	private TableView<Course> courseTable;

	@FXML
	private TableColumn<Course, Integer> idColumn;

	@FXML
	private TableColumn<Course, String> nameColumn;

	@FXML
	private TableColumn<Course, Integer> sizeColumn;

	@FXML
	private TableColumn<Course, String> instructorColumn;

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

	private final CourseDAO courseDAO = new CourseDAO();
	private final UserDAO userDAO = new UserDAO();
	private final scheduler.service.DataExchangeService dataExchangeService = new scheduler.service.DataExchangeService();
	private final ObservableList<Course> courseList =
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
		sizeColumn.setCellValueFactory(new PropertyValueFactory<>("size"));
		instructorColumn.setCellValueFactory(cellData -> {
			User instructor = cellData.getValue().getInstructor();
			return javafx.beans.binding.Bindings.createStringBinding(
				() -> instructor != null ? instructor.getDisplayName() : "None"
			);
		});

		courseTable.setItems(courseList);
		courseTable
			.getSelectionModel()
			.setSelectionMode(SelectionMode.MULTIPLE);
		courseTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Course>) change -> updateToolbarState()
			);

		configurePermissions();
		updateToolbarState();

		loadCourses();
	}

	private void configurePermissions() {
		SessionManager session = SessionManager.getInstance();
		addButton.setVisible(session.hasPermission(Permissions.COURSE_ADD));
		addButton.setManaged(session.hasPermission(Permissions.COURSE_ADD));
		updateButton.setVisible(session.hasPermission(Permissions.COURSE_EDIT));
		updateButton.setManaged(session.hasPermission(Permissions.COURSE_EDIT));
		deleteButton.setVisible(
			session.hasPermission(Permissions.COURSE_DELETE)
		);
		deleteButton.setManaged(
			session.hasPermission(Permissions.COURSE_DELETE)
		);
	}

	private void loadCourses() {
		try {
			List<Course> list = courseDAO.findAll();
			courseList.setAll(list);
			courseTable.getSelectionModel().clearSelection();
			
			// Check if we should select a specific course (from navigation)
			Integer selectedId = SessionManager.getInstance().consumeSelectedCourseId();
			if (selectedId != null) {
				int targetId = selectedId.intValue();
				for (Course course : courseList) {
					if (course.getId() == targetId) {
						courseTable.getSelectionModel().select(course);
						courseTable.scrollTo(course);
						break;
					}
				}
			}
			
			updateToolbarState();
		} catch (SQLException e) {
			showAlert("Error loading courses", e.getMessage());
		}
	}

	@FXML
	void addCourse(ActionEvent event) {
		openCourseDialog(FormMode.ADD, null).ifPresent(data -> {
			try {
				Course course = new Course(data.name, data.size, data.color);
				course.setInstructor(data.instructor);
				courseDAO.insert(course);
				loadCourses();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not add course: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void deleteCourse(ActionEvent event) {
		List<Course> selected = new ArrayList<>(
			courseTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}
		if (!DialogUtils.confirmBulkDelete("course", selected.size())) {
			return;
		}
		try {
			for (Course course : selected) {
				courseDAO.delete(course.getId());
			}
			loadCourses();
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not delete course: " + e.getMessage()
			);
		}
	}

	@FXML
	void updateCourse(ActionEvent event) {
		Course selected = courseTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			return;
		}
		openCourseDialog(FormMode.EDIT, selected).ifPresent(data -> {
			try {
				selected.setName(data.name);
				selected.setSize(data.size);
				selected.setInstructor(data.instructor);
				selected.setColor(data.color);
				courseDAO.update(selected);
				loadCourses();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not update course: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void handleImport(ActionEvent event) {
		java.io.File file = scheduler.util.FileDialogUtils.showOpenDialog(
			courseTable.getScene().getWindow(),
			"Import Courses"
		);
		if (file != null) {
			try {
				dataExchangeService.importCourses(file);
				loadCourses();
				DialogUtils.showInfo("Import Successful", "Courses imported successfully.");
			} catch (Exception e) {
				showAlert("Import Error", "Failed to import courses: " + e.getMessage());
			}
		}
	}

	@FXML
	void handleExport(ActionEvent event) {
		java.io.File file = scheduler.util.FileDialogUtils.showSaveDialog(
			courseTable.getScene().getWindow(),
			"Export Courses",
			"courses.json"
		);
		if (file != null) {
			try {
				List<Course> selected = courseTable.getSelectionModel().getSelectedItems();
				if (selected.isEmpty()) {
					dataExchangeService.exportCourses(file, courseList);
				} else {
					dataExchangeService.exportCourses(file, selected);
				}
				DialogUtils.showInfo("Export Successful", "Courses exported successfully.");
			} catch (Exception e) {
				showAlert("Export Error", "Failed to export courses: " + e.getMessage());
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
		int count = courseTable.getSelectionModel().getSelectedItems().size();
		if (updateButton != null) {
			updateButton.setDisable(count != 1);
		}
		if (deleteButton != null) {
			deleteButton.setDisable(count == 0);
		}
	}

	private Optional<CourseFormData> openCourseDialog(
		FormMode mode,
		Course existing
	) {
		Dialog<CourseFormData> dialog = new Dialog<>();
		dialog.setTitle(mode == FormMode.ADD ? "Add Course" : "Edit Course");
		dialog.setHeaderText(null);
		if (courseTable.getScene() != null) {
			dialog.initOwner(courseTable.getScene().getWindow());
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
		nameField.setPromptText("Course Name");
		TextField sizeField = new TextField();
		sizeField.setPromptText("Size (Students)");
		ColorPicker colorPicker = new ColorPicker();
		colorPicker.setMaxWidth(Double.MAX_VALUE);
		if (existing == null) {
			colorPicker.setValue(randomColor());
		}

		ComboBox<User> instructorCombo = new ComboBox<>();
		instructorCombo.setPromptText("Select Instructor");
		instructorCombo.setMaxWidth(Double.MAX_VALUE);
		try {
			List<User> instructors = userDAO.findByPermission(Permissions.IS_TEACHER);
			instructorCombo.getItems().setAll(instructors);
		} catch (SQLException e) {
			e.printStackTrace();
		}

		instructorCombo.setConverter(new StringConverter<User>() {
			@Override
			public String toString(User user) {
				return user != null ? user.getDisplayName() : "";
			}

			@Override
			public User fromString(String string) {
				return null;
			}
		});

		if (existing != null) {
			nameField.setText(existing.getName());
			sizeField.setText(String.valueOf(existing.getSize()));
			instructorCombo.getSelectionModel().select(existing.getInstructor());
			String existingColor = existing.getColor();
			if (existingColor != null && !existingColor.isEmpty()) {
				try {
					colorPicker.setValue(javafx.scene.paint.Color.web(existingColor));
				} catch (IllegalArgumentException ex) {
					// ignore invalid stored color
				}
			}
		}

		GridPane grid = new GridPane();
		grid.setHgap(12);
		grid.setVgap(12);
		grid.setPadding(new Insets(10, 10, 10, 10));
		grid.addRow(0, new javafx.scene.control.Label("Name"), nameField);
		grid.addRow(1, new javafx.scene.control.Label("Size"), sizeField);
		grid.addRow(2, new javafx.scene.control.Label("Instructor"), instructorCombo);
		grid.addRow(3, new javafx.scene.control.Label("Color"), colorPicker);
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
					.or(sizeField.textProperty().isEmpty())
			);

		submitButton.addEventFilter(ActionEvent.ACTION, evt -> {
			if (!isInteger(sizeField.getText())) {
				showAlert("Validation Error", "Size must be a number.");
				evt.consume();
			}
		});

		dialog.setResultConverter(dialogButton -> {
			if (dialogButton == submitButtonType) {
				int size = Integer.parseInt(sizeField.getText().trim());
				String colorHex = toHexColor(colorPicker.getValue());
				return new CourseFormData(nameField.getText().trim(), size, instructorCombo.getValue(), colorHex);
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

	private static String toHexColor(javafx.scene.paint.Color color) {
		if (color == null) {
			color = randomColor();
		}
		int r = (int) Math.round(color.getRed() * 255);
		int g = (int) Math.round(color.getGreen() * 255);
		int b = (int) Math.round(color.getBlue() * 255);
		return String.format("#%02X%02X%02X", r, g, b);
	}

	private static Color randomColor() {
		int rgb = (int) (Math.random() * 0xFFFFFF);
		return Color.rgb(
			(rgb >> 16) & 0xFF,
			(rgb >> 8) & 0xFF,
			rgb & 0xFF
		);
	}

	private record CourseFormData(String name, int size, User instructor, String color) {}
}
