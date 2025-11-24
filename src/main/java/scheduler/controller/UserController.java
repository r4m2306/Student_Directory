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
import scheduler.dao.UserDAO;
import scheduler.model.User;

public class UserController {

	@FXML
	private TextField nameField;

	@FXML
	private TextField roleField;

	@FXML
	private TextField departmentField;

	@FXML
	private TextField emailField;

	@FXML
	private TableView<User> userTable;

	@FXML
	private TableColumn<User, Integer> idColumn;

	@FXML
	private TableColumn<User, String> nameColumn;

	@FXML
	private TableColumn<User, String> roleColumn;

	@FXML
	private TableColumn<User, String> departmentColumn;

	@FXML
	private TableColumn<User, String> emailColumn;

	private final UserDAO userDAO = new UserDAO();
	private final ObservableList<User> userList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
		idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
		nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
		roleColumn.setCellValueFactory(new PropertyValueFactory<>("role"));
		departmentColumn.setCellValueFactory(
			new PropertyValueFactory<>("department")
		);
		emailColumn.setCellValueFactory(new PropertyValueFactory<>("email"));

		userTable.setItems(userList);

		userTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				if (newSelection != null) {
					nameField.setText(newSelection.getName());
					roleField.setText(newSelection.getRole());
					departmentField.setText(newSelection.getDepartment());
					emailField.setText(newSelection.getEmail());
				}
			});

		loadUsers();
	}

	private void loadUsers() {
		try {
			List<User> list = userDAO.findAll();
			userList.setAll(list);
		} catch (SQLException e) {
			showAlert("Error loading users", e.getMessage());
		}
	}

	@FXML
	void addUser(ActionEvent event) {
		String name = nameField.getText();
		String role = roleField.getText();
		String department = departmentField.getText();
		String email = emailField.getText();

		if (name.isEmpty() || role.isEmpty()) {
			showAlert("Validation Error", "Name and Role are required.");
			return;
		}

		try {
			User user = new User(name, role, department, email);
			userDAO.insert(user);
			clearFields(null);
			loadUsers();
		} catch (SQLException e) {
			showAlert("Database Error", "Could not add user: " + e.getMessage());
		}
	}

	@FXML
	void deleteUser(ActionEvent event) {
		User selected = userTable.getSelectionModel().getSelectedItem();
		if (selected != null) {
			try {
				userDAO.delete(selected.getId());
				loadUsers();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not delete user: " + e.getMessage()
				);
			}
		} else {
			showAlert("Selection Error", "Please select a user to delete.");
		}
	}

	@FXML
	void updateUser(ActionEvent event) {
		User selected = userTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			showAlert("Selection Error", "Please select a user to update.");
			return;
		}

		String name = nameField.getText();
		String role = roleField.getText();
		String department = departmentField.getText();
		String email = emailField.getText();

		if (name.isEmpty() || role.isEmpty()) {
			showAlert("Validation Error", "Name and Role are required.");
			return;
		}

		try {
			selected.setName(name);
			selected.setRole(role);
			selected.setDepartment(department);
			selected.setEmail(email);
			userDAO.update(selected);
			clearFields(null);
			loadUsers();
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not update user: " + e.getMessage()
			);
		}
	}

	@FXML
	void clearFields(ActionEvent event) {
		nameField.clear();
		roleField.clear();
		departmentField.clear();
		emailField.clear();
		userTable.getSelectionModel().clearSelection();
	}

	private void showAlert(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}
}
