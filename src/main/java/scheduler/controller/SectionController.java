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
import scheduler.dao.SectionDAO;
import scheduler.model.Section;

public class SectionController {

	@FXML
	private TextField nameField;

	@FXML
	private TextField sizeField;

	@FXML
	private TextField durationField;

	@FXML
	private TableView<Section> sectionTable;

	@FXML
	private TableColumn<Section, Integer> idColumn;

	@FXML
	private TableColumn<Section, String> nameColumn;

	@FXML
	private TableColumn<Section, Integer> sizeColumn;

	@FXML
	private TableColumn<Section, Integer> durationColumn;

	private final SectionDAO sectionDAO = new SectionDAO();
	private final ObservableList<Section> sectionList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
		idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
		nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
		sizeColumn.setCellValueFactory(new PropertyValueFactory<>("size"));
		durationColumn.setCellValueFactory(
			new PropertyValueFactory<>("durationMinutes")
		);

		sectionTable.setItems(sectionList);

		sectionTable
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

		loadSections();
	}

	private void loadSections() {
		try {
			List<Section> list = sectionDAO.findAll();
			sectionList.setAll(list);
		} catch (SQLException e) {
			showAlert("Error loading sections", e.getMessage());
		}
	}

	@FXML
	void addSection(ActionEvent event) {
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
			Section section = new Section(name, size, duration, color);
			sectionDAO.insert(section);
			nameField.clear();
			sizeField.clear();
			durationField.setText("60");
			loadSections();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Size and Duration must be numbers.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not add section: " + e.getMessage()
			);
		}
	}

	@FXML
	void deleteSection(ActionEvent event) {
		Section selected = sectionTable.getSelectionModel().getSelectedItem();
		if (selected != null) {
			try {
				sectionDAO.delete(selected.getId());
				loadSections();
			} catch (SQLException e) {
				showAlert(
					"Database Error",
					"Could not delete section: " + e.getMessage()
				);
			}
		} else {
			showAlert("Selection Error", "Please select a section to delete.");
		}
	}

	@FXML
	void updateSection(ActionEvent event) {
		Section selected = sectionTable.getSelectionModel().getSelectedItem();
		if (selected == null) {
			showAlert("Selection Error", "Please select a section to update.");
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
			sectionDAO.update(selected);
			clearFields(null);
			loadSections();
		} catch (NumberFormatException e) {
			showAlert("Validation Error", "Size and Duration must be numbers.");
		} catch (SQLException e) {
			showAlert(
				"Database Error",
				"Could not update section: " + e.getMessage()
			);
		}
	}

	@FXML
	void clearFields(ActionEvent event) {
		nameField.clear();
		sizeField.clear();
		durationField.setText("60");
		sectionTable.getSelectionModel().clearSelection();
	}

	private void showAlert(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}
}
