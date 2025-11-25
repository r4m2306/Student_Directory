package scheduler.controller;

import java.io.IOException;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import scheduler.app.App;
import scheduler.model.User;
import scheduler.service.AuthService;
import scheduler.service.SessionManager;

public class LoginController {

	@FXML
	private TextField usernameField;

	@FXML
	private PasswordField passwordField;

	@FXML
	private Label errorLabel;

	@FXML
	private Button loginButton;

	private final AuthService authService = new AuthService();

	@FXML
	public void initialize() {
		// Allow Enter key to submit login
		passwordField.setOnKeyPressed(event -> {
			if (event.getCode() == KeyCode.ENTER) {
				handleLogin(null);
			}
		});
		
		usernameField.setOnKeyPressed(event -> {
			if (event.getCode() == KeyCode.ENTER) {
				passwordField.requestFocus();
			}
		});
	}

	@FXML
	void handleLogin(ActionEvent event) {
		String username = usernameField.getText().trim();
		String password = passwordField.getText();

		// Validate input
		if (username.isEmpty() || password.isEmpty()) {
			showError("Please enter both username and password.");
			return;
		}

		// Attempt authentication
		User user = authService.authenticate(username, password);
		if (user == null) {
			showError("Invalid username or password.");
			passwordField.clear();
			return;
		}

		// Login successful
		SessionManager.getInstance().setCurrentUser(user);
		
		try {
			App.setRoot("MainView");
		} catch (IOException e) {
			showError("Failed to load main view: " + e.getMessage());
		}
	}

	private void showError(String message) {
		errorLabel.setText(message);
		errorLabel.setVisible(true);
		errorLabel.setManaged(true);
	}
}
