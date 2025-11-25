package scheduler.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

public class DashboardController {

	@FXML
	private Label activeSectionsLabel;

	@FXML
	private Label coursesScheduledLabel;

	@FXML
	private Label roomUtilLabel;

	@FXML
	public void initialize() {
		// Placeholder values until real analytics are wired up
		activeSectionsLabel.setText("12");
		coursesScheduledLabel.setText("34");
		roomUtilLabel.setText("82%");
	}
}
