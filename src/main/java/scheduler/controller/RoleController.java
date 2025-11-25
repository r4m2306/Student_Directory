package scheduler.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleIntegerProperty;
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
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import scheduler.dao.PermissionDAO;
import scheduler.dao.RoleDAO;
import scheduler.model.Permission;
import scheduler.model.Role;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.DialogUtils;

public class RoleController {

	@FXML
	private TableView<Role> roleTable;

	@FXML
	private TableColumn<Role, Integer> idColumn;

	@FXML
	private TableColumn<Role, String> nameColumn;

	@FXML
	private TableColumn<Role, String> descriptionColumn;

	@FXML
	private TableColumn<Role, Integer> permissionCountColumn;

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

	private final RoleDAO roleDAO = new RoleDAO();
	private final PermissionDAO permissionDAO = new PermissionDAO();
	private final scheduler.service.DataExchangeService dataExchangeService = new scheduler.service.DataExchangeService();
	private final ObservableList<Role> roleList =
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
		nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
		descriptionColumn.setCellValueFactory(
			new PropertyValueFactory<>("description")
		);
		permissionCountColumn.setCellValueFactory(cellData ->
			new SimpleIntegerProperty(
				cellData.getValue().getPermissions().size()
			).asObject()
		);

		roleTable.setItems(roleList);
		roleTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
		roleTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Role>) change -> updateToolbarState()
			);

		// Set permissions
		configurePermissions();
		updateToolbarState();

		loadRoles();
	}

	private void configurePermissions() {
		SessionManager session = SessionManager.getInstance();
		addButton.setVisible(session.hasPermission(Permissions.ROLE_ADD));
		addButton.setManaged(session.hasPermission(Permissions.ROLE_ADD));
		updateButton.setVisible(session.hasPermission(Permissions.ROLE_EDIT));
		updateButton.setManaged(session.hasPermission(Permissions.ROLE_EDIT));
		deleteButton.setVisible(session.hasPermission(Permissions.ROLE_DELETE));
		deleteButton.setManaged(session.hasPermission(Permissions.ROLE_DELETE));
		importButton.setVisible(session.hasPermission(Permissions.ROLE_ADD));
		importButton.setManaged(session.hasPermission(Permissions.ROLE_ADD));
		exportButton.setVisible(session.hasPermission(Permissions.ROLE_VIEW));
		exportButton.setManaged(session.hasPermission(Permissions.ROLE_VIEW));
	}

	private void loadRoles() {
		try {
			List<Role> list = roleDAO.findAll();
			roleList.setAll(list);
			roleTable.getSelectionModel().clearSelection();
			updateToolbarState();
		} catch (SQLException e) {
			showAlert("Error loading roles", e.getMessage());
		}
	}

	@FXML
	void addRole(ActionEvent event) {
		openRoleDialog(FormMode.ADD, null).ifPresent(data -> {
			try {
				Role role = new Role(data.name, data.description);
				role.setPermissions(data.permissions);
				roleDAO.insert(role);
				loadRoles();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not add role: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void deleteRole(ActionEvent event) {
		List<Role> selected = new ArrayList<>(
			roleTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}

		// Prevent deleting "Admin" role
		if (
			selected
				.stream()
				.anyMatch(r -> "Admin".equalsIgnoreCase(r.getName()))
		) {
			showAlert("Cannot Delete", "The Admin role cannot be deleted.");
			return;
		}

		if (!DialogUtils.confirmBulkDelete("role", selected.size())) {
			return;
		}
		try {
			for (Role role : selected) {
				roleDAO.delete(role.getId());
			}
			loadRoles();
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not delete role: " + e.getMessage()
			);
		}
	}

	@FXML
	void updateRole(ActionEvent event) {
		Role selected = roleTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			return;
		}
		openRoleDialog(FormMode.EDIT, selected).ifPresent(data -> {
			try {
				selected.setName(data.name);
				selected.setDescription(data.description);
				selected.setPermissions(data.permissions);
				roleDAO.update(selected);
				loadRoles();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not update role: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void handleImport(ActionEvent event) {
		javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
		fileChooser.setTitle("Import Roles");
		fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("JSON Files", "*.json"));
		java.io.File file = fileChooser.showOpenDialog(roleTable.getScene().getWindow());
		if (file != null) {
			try {
				dataExchangeService.importRoles(file);
				loadRoles();
				DialogUtils.showInfo("Import Successful", "Roles imported successfully.");
			} catch (Exception e) {
				DialogUtils.showError("Import Failed", "Could not import roles: " + e.getMessage());
			}
		}
	}

	@FXML
	void handleExport(ActionEvent event) {
		javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
		fileChooser.setTitle("Export Roles");
		fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("JSON Files", "*.json"));
		fileChooser.setInitialFileName("roles.json");
		java.io.File file = fileChooser.showSaveDialog(roleTable.getScene().getWindow());
		if (file != null) {
			try {
				dataExchangeService.exportRoles(file, roleList);
				DialogUtils.showInfo("Export Successful", "Roles exported successfully.");
			} catch (Exception e) {
				DialogUtils.showError("Export Failed", "Could not export roles: " + e.getMessage());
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
		int count = roleTable.getSelectionModel().getSelectedItems().size();
		if (updateButton != null) {
			updateButton.setDisable(count != 1);
		}
		if (deleteButton != null) {
			deleteButton.setDisable(count == 0);
		}
	}

	private Optional<RoleFormData> openRoleDialog(
		FormMode mode,
		Role existing
	) {
		Dialog<RoleFormData> dialog = new Dialog<>();
		dialog.setTitle(mode == FormMode.ADD ? "Add Role" : "Edit Role");
		dialog.setHeaderText(null);
		if (roleTable.getScene() != null) {
			dialog.initOwner(roleTable.getScene().getWindow());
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
		nameField.setPromptText("Role Name");
		TextField descriptionField = new TextField();
		descriptionField.setPromptText("Description");

		// Load all permissions and group by category
		List<Permission> allPermissions = new ArrayList<>();
		try {
			allPermissions = permissionDAO.findAll();
		} catch (SQLException e) {
			showAlert("Error", "Could not load permissions: " + e.getMessage());
		}

		// Group permissions by category
		var permissionsByCategory = allPermissions
			.stream()
			.collect(Collectors.groupingBy(Permission::getCategory));

		VBox permissionsBox = new VBox(8);
		List<CheckBox> permissionCheckboxes = new ArrayList<>();

		for (var entry : permissionsByCategory.entrySet()) {
			VBox categoryBox = new VBox(4);
			for (Permission perm : entry.getValue()) {
				CheckBox cb = new CheckBox(perm.getName());
				cb.setUserData(perm);
				if (
					existing != null && existing.getPermissions().contains(perm)
				) {
					cb.setSelected(true);
				}
				permissionCheckboxes.add(cb);
				categoryBox.getChildren().add(cb);
			}
			TitledPane titledPane = new TitledPane(entry.getKey(), categoryBox);
			titledPane.setExpanded(false);
			permissionsBox.getChildren().add(titledPane);
		}

		ScrollPane scrollPane = new ScrollPane(permissionsBox);
		scrollPane.setFitToWidth(true);
		scrollPane.setPrefHeight(300);

		if (existing != null) {
			nameField.setText(existing.getName());
			descriptionField.setText(existing.getDescription());
		}

		GridPane grid = new GridPane();
		grid.setHgap(12);
		grid.setVgap(12);
		grid.setPadding(new Insets(10, 10, 10, 10));
		grid.addRow(0, new Label("Name"), nameField);
		grid.addRow(1, new Label("Description"), descriptionField);
		grid.add(new Label("Permissions"), 0, 2);
		grid.add(scrollPane, 0, 3, 2, 1);
		dialog.getDialogPane().setContent(grid);
		dialog.getDialogPane().setPrefWidth(500);

		Node submitButton = dialog
			.getDialogPane()
			.lookupButton(submitButtonType);
		submitButton.disableProperty().bind(nameField.textProperty().isEmpty());

		dialog.setResultConverter(dialogButton -> {
			if (dialogButton == submitButtonType) {
				List<Permission> selectedPermissions = permissionCheckboxes
					.stream()
					.filter(CheckBox::isSelected)
					.map(cb -> (Permission) cb.getUserData())
					.collect(Collectors.toList());
				return new RoleFormData(
					nameField.getText().trim(),
					descriptionField.getText().trim(),
					selectedPermissions
				);
			}
			return null;
		});

		return dialog.showAndWait();
	}

	private enum FormMode {
		ADD,
		EDIT,
	}

	private record RoleFormData(
		String name,
		String description,
		List<Permission> permissions
	) {}
}
