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
import javafx.scene.control.Dialog;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.paint.Color;
import scheduler.dao.SectionDAO;
import scheduler.model.Section;
import scheduler.service.Permissions;
import scheduler.service.SessionManager;
import scheduler.util.DialogUtils;

public class SectionController {

	@FXML
	private TableView<Section> sectionTable;

	@FXML
	private TableColumn<Section, Integer> idColumn;

	@FXML
	private TableColumn<Section, String> nameColumn;

	@FXML
	private TableColumn<Section, Integer> yearLevelColumn;

	@FXML
	private TableColumn<Section, Integer> semesterColumn;

	@FXML
	private TableColumn<Section, Integer> studentCountColumn;

	@FXML
	private TableColumn<Section, String> colorColumn;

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

	private final SectionDAO sectionDAO = new SectionDAO();
	private final scheduler.service.DataExchangeService dataExchangeService = new scheduler.service.DataExchangeService();
	private final ObservableList<Section> sectionList =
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
		yearLevelColumn.setCellValueFactory(
			new PropertyValueFactory<>("yearLevel")
		);
		semesterColumn.setCellValueFactory(
			new PropertyValueFactory<>("semester")
		);
		studentCountColumn.setCellValueFactory(
			new PropertyValueFactory<>("studentCount")
		);
		colorColumn.setCellValueFactory(new PropertyValueFactory<>("color"));

		sectionTable.setItems(sectionList);
		sectionTable
			.getSelectionModel()
			.setSelectionMode(SelectionMode.MULTIPLE);
		sectionTable
			.getSelectionModel()
			.getSelectedItems()
			.addListener(
				(ListChangeListener<Section>) change -> updateToolbarState()
			);

		configurePermissions();
		updateToolbarState();

		loadSections();
	}

	private void configurePermissions() {
		SessionManager session = SessionManager.getInstance();
		addButton.setVisible(session.hasPermission(Permissions.SECTION_ADD));
		addButton.setManaged(session.hasPermission(Permissions.SECTION_ADD));
		updateButton.setVisible(
			session.hasPermission(Permissions.SECTION_EDIT)
		);
		updateButton.setManaged(
			session.hasPermission(Permissions.SECTION_EDIT)
		);
		deleteButton.setVisible(
			session.hasPermission(Permissions.SECTION_DELETE)
		);
		deleteButton.setManaged(
			session.hasPermission(Permissions.SECTION_DELETE)
		);
	}

	private void loadSections() {
		try {
			List<Section> list = sectionDAO.findAll();
			sectionList.setAll(list);
			sectionTable.getSelectionModel().clearSelection();
			updateToolbarState();
		} catch (SQLException e) {
			showAlert("Error loading sections", e.getMessage());
		}
	}

	@FXML
	void addSection(ActionEvent event) {
		openSectionDialog(FormMode.ADD, null).ifPresent(data -> {
			try {
				Section section = new Section(
					data.name,
					data.yearLevel,
					data.semester
				);
				section.setColor(data.color);
				sectionDAO.insert(section);
				loadSections();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not add section: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void deleteSection(ActionEvent event) {
		List<Section> selected = new ArrayList<>(
			sectionTable.getSelectionModel().getSelectedItems()
		);
		if (selected.isEmpty()) {
			return;
		}
		if (!DialogUtils.confirmBulkDelete("section", selected.size())) {
			return;
		}
		try {
			for (Section section : selected) {
				sectionDAO.delete(section.getId());
			}
			loadSections();
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not delete section: " + e.getMessage()
			);
		}
	}

	@FXML
	void updateSection(ActionEvent event) {
		Section selected = sectionTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			return;
		}
		openSectionDialog(FormMode.EDIT, selected).ifPresent(data -> {
			try {
				selected.setName(data.name);
				selected.setYearLevel(data.yearLevel);
				selected.setSemester(data.semester);
				selected.setColor(data.color);
				sectionDAO.update(selected);
				loadSections();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not update section: " + e.getMessage()
				);
			}
		});
	}

	@FXML
	void handleImport(ActionEvent event) {
		java.io.File file = scheduler.util.FileDialogUtils.showOpenDialog(
			sectionTable.getScene().getWindow(),
			"Import Sections"
		);
		if (file != null) {
			try {
				dataExchangeService.importSections(file);
				loadSections();
				DialogUtils.showInfo("Import Successful", "Sections imported successfully.");
			} catch (Exception e) {
				showAlert("Import Error", "Failed to import sections: " + e.getMessage());
			}
		}
	}

	@FXML
	void handleExport(ActionEvent event) {
		java.io.File file = scheduler.util.FileDialogUtils.showSaveDialog(
			sectionTable.getScene().getWindow(),
			"Export Sections",
			"sections.json"
		);
		if (file != null) {
			try {
				List<Section> selected = sectionTable.getSelectionModel().getSelectedItems();
				if (selected.isEmpty()) {
					dataExchangeService.exportSections(file, sectionList);
				} else {
					dataExchangeService.exportSections(file, selected);
				}
				DialogUtils.showInfo("Export Successful", "Sections exported successfully.");
			} catch (Exception e) {
				showAlert("Export Error", "Failed to export sections: " + e.getMessage());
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
		int count = sectionTable.getSelectionModel().getSelectedItems().size();
		if (updateButton != null) {
			updateButton.setDisable(count != 1);
		}
		if (deleteButton != null) {
			deleteButton.setDisable(count == 0);
		}
	}

	private Optional<SectionFormData> openSectionDialog(
		FormMode mode,
		Section existing
	) {
		Dialog<SectionFormData> dialog = new Dialog<>();
		dialog.setTitle(mode == FormMode.ADD ? "Add Section" : "Edit Section");
		dialog.setHeaderText(null);
		if (sectionTable.getScene() != null) {
			dialog.initOwner(sectionTable.getScene().getWindow());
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
		nameField.setPromptText("Section Name");
		TextField yearLevelField = new TextField();
		yearLevelField.setPromptText("Year Level (1-4)");
		TextField semesterField = new TextField();
		semesterField.setPromptText("Semester (1-2)");
		ColorPicker colorPicker = new ColorPicker();
		colorPicker.setMaxWidth(Double.MAX_VALUE);
		if (existing == null) {
			colorPicker.setValue(Color.web(generateRandomColor()));
		}

		if (existing != null) {
			nameField.setText(existing.getName());
			yearLevelField.setText(String.valueOf(existing.getYearLevel()));
			semesterField.setText(String.valueOf(existing.getSemester()));
			String existingColor = existing.getColor();
			if (existingColor != null && !existingColor.isEmpty()) {
				try {
					colorPicker.setValue(javafx.scene.paint.Color.web(existingColor));
				} catch (IllegalArgumentException ex) {
					// Ignore invalid stored color, leave picker default
				}
			}
		}

		GridPane grid = new GridPane();
		grid.setHgap(12);
		grid.setVgap(12);
		grid.setPadding(new Insets(10, 10, 10, 10));
		grid.addRow(0, new javafx.scene.control.Label("Name"), nameField);
		grid.addRow(
			1,
			new javafx.scene.control.Label("Year Level"),
			yearLevelField
		);
		grid.addRow(
			2,
			new javafx.scene.control.Label("Semester"),
			semesterField
		);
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
					.or(yearLevelField.textProperty().isEmpty())
					.or(semesterField.textProperty().isEmpty())
			);

		dialog.setResultConverter(dialogButton -> {
			if (dialogButton == submitButtonType) {
				try {
					int year = Integer.parseInt(
						yearLevelField.getText().trim()
					);
					int sem = Integer.parseInt(semesterField.getText().trim());
					String colorHex = toHexColor(colorPicker.getValue());
					return new SectionFormData(
						nameField.getText().trim(),
						year,
						sem,
						colorHex
					);
				} catch (NumberFormatException e) {
					return null;
				}
			}
			return null;
		});

		return dialog.showAndWait();
	}

	private enum FormMode {
		ADD,
		EDIT,
	}

	private static String toHexColor(javafx.scene.paint.Color color) {
		if (color == null) {
			return generateRandomColor();
		}
		int r = (int) Math.round(color.getRed() * 255);
		int g = (int) Math.round(color.getGreen() * 255);
		int b = (int) Math.round(color.getBlue() * 255);
		return String.format("#%02X%02X%02X", r, g, b);
	}

	private static String generateRandomColor() {
		int rgb = (int) (Math.random() * 0xFFFFFF);
		return String.format("#%06X", rgb);
	}

	private record SectionFormData(String name, int yearLevel, int semester, String color) {}
}
