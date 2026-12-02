package scheduler.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

public class DashboardController {

	@FXML
	private Label lowStockValueLabel;

	@FXML
	private Label todaysSalesValueLabel;

	@FXML
	private Label suppliersCountLabel;

	@FXML
	private Label totalProductsLabel;

	@FXML
	private Label suppliersManagedLabel;

	@FXML
	public void initialize() {
		// Placeholder values until real analytics are wired up
		lowStockValueLabel.setText("5");
		todaysSalesValueLabel.setText("PHP 12,450");
		suppliersCountLabel.setText("18");
		totalProductsLabel.setText("248");
		suppliersManagedLabel.setText("18");
	}
}
