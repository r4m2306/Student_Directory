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
	private TextField yearLevelField;

	@FXML
	private TableView<Section> sectionTable;

	@FXML
	private TableColumn<Section, Integer> idColumn;

	@FXML
	private TableColumn<Section, String> nameColumn;

	@FXML
	private TableColumn<Section, String> yearLevelColumn;

	private final SectionDAO sectionDAO = new SectionDAO();
	private final ObservableList<Section> sectionList =
		FXCollections.observableArrayList();

	@FXML
	public void initialize() {
		idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
		nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
		yearLevelColumn.setCellValueFactory(
			new PropertyValueFactory<>("yearLevel")
		);

		sectionTable.setItems(sectionList);

		sectionTable
			.getSelectionModel()
			.selectedItemProperty()
			.addListener((obs, oldSelection, newSelection) -> {
				if (newSelection != null) {
					nameField.setText(newSelection.getName());
					yearLevelField.setText(newSelection.getYearLevel());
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
		String yearLevel = yearLevelField.getText();

		if (name.isEmpty() || yearLevel.isEmpty()) {
			showAlert("Validation Error", "Name and Year Level are required.");
			return;
		}

		try {
			Section section = new Section(name, yearLevel);
			sectionDAO.insert(section);
			clearFields(null);
			loadSections();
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
		String yearLevel = yearLevelField.getText();

		if (name.isEmpty() || yearLevel.isEmpty()) {
			showAlert("Validation Error", "Name and Year Level are required.");
			return;
		}

		try {
			selected.setName(name);
			selected.setYearLevel(yearLevel);
			sectionDAO.update(selected);
			clearFields(null);
			loadSections();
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
		yearLevelField.clear();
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
