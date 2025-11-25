package scheduler.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javafx.beans.property.SimpleStringProperty;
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
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import scheduler.dao.RoleDAO;
import scheduler.dao.UserDAO;
import scheduler.model.Role;
import scheduler.model.User;
import scheduler.service.AuthService;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.DialogUtils;

public class UserController {

	@FXML
	private TableView<User> userTable;

	@FXML
	private TableColumn<User, Integer> idColumn;

	@FXML
	private TableColumn<User, String> usernameColumn;

	@FXML
	private TableColumn<User, String> displayNameColumn;

	@FXML
	private TableColumn<User, String> roleColumn;

	@FXML
	private TableColumn<User, String> activeColumn;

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

	private final UserDAO userDAO = new UserDAO();
	private final RoleDAO roleDAO = new RoleDAO();
	private final scheduler.service.DataExchangeService dataExchangeService = new scheduler.service.DataExchangeService();
	private final ObservableList<User> userList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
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
		usernameColumn.setCellValueFactory(
			new PropertyValueFactory<>("username")
		);
		displayNameColumn.setCellValueFactory(
			new PropertyValueFactory<>("displayName")
		);
		roleColumn.setCellValueFactory(cellData -> {
			Role role = cellData.getValue().getRole();
			return new SimpleStringProperty(
				role != null ? role.getName() : "No Role"
			);
		});
		activeColumn.setCellValueFactory(cellData ->
			new SimpleStringProperty(
				cellData.getValue().isActive() ? "Yes" : "No"
			)
		);

		userTable.setItems(userList);
		userTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
		userTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<User>) change -> updateToolbarState()
			);

		// Set permissions
		configurePermissions();
		updateToolbarState();

		loadUsers();
	}

	private void configurePermissions() {
		SessionManager session = SessionManager.getInstance();
		addButton.setVisible(session.hasPermission(Permissions.USER_ADD));
		addButton.setManaged(session.hasPermission(Permissions.USER_ADD));
		updateButton.setVisible(session.hasPermission(Permissions.USER_EDIT));
		updateButton.setManaged(session.hasPermission(Permissions.USER_EDIT));
		deleteButton.setVisible(session.hasPermission(Permissions.USER_DELETE));
		deleteButton.setManaged(session.hasPermission(Permissions.USER_DELETE));
		importButton.setVisible(session.hasPermission(Permissions.USER_ADD));
		importButton.setManaged(session.hasPermission(Permissions.USER_ADD));
		exportButton.setVisible(session.hasPermission(Permissions.USER_VIEW));
		exportButton.setManaged(session.hasPermission(Permissions.USER_VIEW));
	}

	private void loadUsers() {
		try {
			List<User> list = userDAO.findAll();
			userList.setAll(list);
			userTable.getSelectionModel().clearSelection();
			updateToolbarState();
		} catch (SQLException e) {
			showAlert("Error loading users", e.getMessage());
		}
	}

	@FXML
	void addUser(ActionEvent event) {
		openUserDialog(FormMode.ADD, null).ifPresent(data -> {
			try {
				User user = new User(
					data.username,
					AuthService.hashPassword(data.password),
					data.displayName
				);
				user.setActive(data.active);
				user.setRole(data.role);
				userDAO.insert(user);
				loadUsers();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not add user: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void deleteUser(ActionEvent event) {
		List<User> selected = new ArrayList<>(
			userTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}

		// Prevent deleting the current user
		User currentUser = SessionManager.getInstance().getCurrentUser();
		if (selected.stream().anyMatch(u -> u.getId() == currentUser.getId())) {
			showAlert("Cannot Delete", "You cannot delete your own account.");
			return;
		}

		if (!DialogUtils.confirmBulkDelete("user", selected.size())) {
			return;
		}
		try {
			for (User user : selected) {
				userDAO.delete(user.getId());
			}
			loadUsers();
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not delete user: " + e.getMessage()
			);
		}
	}

	@FXML
	void updateUser(ActionEvent event) {
		User selected = userTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			return;
		}
		openUserDialog(FormMode.EDIT, selected).ifPresent(data -> {
			try {
				selected.setUsername(data.username);
				selected.setDisplayName(data.displayName);
				selected.setActive(data.active);
				selected.setRole(data.role);
				if (data.password != null && !data.password.isEmpty()) {
					selected.setPasswordHash(
						AuthService.hashPassword(data.password)
					);
				}
				userDAO.update(selected);
				loadUsers();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not update user: " + e.getMessage()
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
		int count = userTable.getSelectionModel().getSelectedItems().size();
		if (updateButton != null) {
			updateButton.setDisable(count != 1);
		}
		if (deleteButton != null) {
			deleteButton.setDisable(count == 0);
		}
	}

	private Optional<UserFormData> openUserDialog(
		FormMode mode,
		User existing
	) {
		Dialog<UserFormData> dialog = new Dialog<>();
		dialog.setTitle(mode == FormMode.ADD ? "Add User" : "Edit User");
		dialog.setHeaderText(null);
		if (userTable.getScene() != null) {
			dialog.initOwner(userTable.getScene().getWindow());
		}
		ButtonType submitButtonType = new ButtonType(
			mode == FormMode.ADD ? "Add" : "Update",
			ButtonData.OK_DONE
		);
		dialog
			.getDialogPane()
			.getButtonTypes()
			.addAll(submitButtonType, ButtonType.CANCEL);

		TextField usernameField = new TextField();
		usernameField.setPromptText("Username");
		TextField displayNameField = new TextField();
		displayNameField.setPromptText("Display Name");
		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText(
			mode == FormMode.ADD
				? "Password"
				: "New Password (leave empty to keep)"
		);
		CheckBox activeCheckBox = new CheckBox("Active");
		activeCheckBox.setSelected(true);
		ComboBox<Role> roleComboBox = new ComboBox<>();

		// Load roles
		try {
			List<Role> roles = roleDAO.findAll();
			roleComboBox.getItems().add(null); // Allow no role
			roleComboBox.getItems().addAll(roles);
		} catch (SQLException e) {
			showAlert("Error", "Could not load roles: " + e.getMessage());
		}

		if (existing != null) {
			usernameField.setText(existing.getUsername());
			displayNameField.setText(existing.getDisplayName());
			activeCheckBox.setSelected(existing.isActive());
			roleComboBox.setValue(existing.getRole());
		}

		GridPane grid = new GridPane();
		grid.setHgap(12);
		grid.setVgap(12);
		grid.setPadding(new Insets(10, 10, 10, 10));
		grid.addRow(0, new Label("Username"), usernameField);
		grid.addRow(1, new Label("Display Name"), displayNameField);
		grid.addRow(2, new Label("Password"), passwordField);
		grid.addRow(3, new Label("Role"), roleComboBox);
		grid.addRow(4, new Label("Status"), activeCheckBox);
		dialog.getDialogPane().setContent(grid);

		Node submitButton = dialog
			.getDialogPane()
			.lookupButton(submitButtonType);

		// Validation binding
		if (mode == FormMode.ADD) {
			submitButton
				.disableProperty()
				.bind(
					usernameField
						.textProperty()
						.isEmpty()
						.or(passwordField.textProperty().isEmpty())
				);
		} else {
			submitButton
				.disableProperty()
				.bind(usernameField.textProperty().isEmpty());
		}

		dialog.setResultConverter(dialogButton -> {
			if (dialogButton == submitButtonType) {
				return new UserFormData(
					usernameField.getText().trim(),
					displayNameField.getText().trim(),
					passwordField.getText(),
					activeCheckBox.isSelected(),
					roleComboBox.getValue()
				);
			}
			return null;
		});

		return dialog.showAndWait();
	}

	@FXML
	void handleImport(ActionEvent event) {
		javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
		fileChooser.setTitle("Import Users");
		fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("JSON Files", "*.json"));
		java.io.File file = fileChooser.showOpenDialog(userTable.getScene().getWindow());
		if (file != null) {
			try {
				dataExchangeService.importUsers(file);
				loadUsers();
				DialogUtils.showInfo("Import Successful", "Users imported successfully.");
			} catch (Exception e) {
				DialogUtils.showError("Import Failed", "Could not import users: " + e.getMessage());
			}
		}
	}

	@FXML
	void handleExport(ActionEvent event) {
		javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
		fileChooser.setTitle("Export Users");
		fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("JSON Files", "*.json"));
		fileChooser.setInitialFileName("users.json");
		java.io.File file = fileChooser.showSaveDialog(userTable.getScene().getWindow());
		if (file != null) {
			try {
				dataExchangeService.exportUsers(file, userList);
				DialogUtils.showInfo("Export Successful", "Users exported successfully.");
			} catch (Exception e) {
				DialogUtils.showError("Export Failed", "Could not export users: " + e.getMessage());
			}
		}
	}

	private enum FormMode {
		ADD,
		EDIT,
	}

	private record UserFormData(
		String username,
		String displayName,
		String password,
		boolean active,
		Role role
	) {}
}
