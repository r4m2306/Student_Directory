package scheduler.ui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import scheduler.service.SchedulerSystem;
import scheduler.user.User;

/**
 * Login and registration view for the Scheduler application.
 */
public final class SchedulerLoginView {

	public record AuthenticationResult(User user, boolean newlyRegistered) {}

	private final SchedulerSystem schedulerSystem;
	private final Consumer<AuthenticationResult> onAuthenticated;
	private final BorderPane root;

	public SchedulerLoginView(
		SchedulerSystem schedulerSystem,
		Consumer<AuthenticationResult> onAuthenticated
	) {
		this.schedulerSystem = schedulerSystem;
		this.onAuthenticated = onAuthenticated;
		this.root = buildRoot();
	}

	public Parent getRoot() {
		return root;
	}

	private BorderPane buildRoot() {
		BorderPane container = new BorderPane();
		container.setPadding(new Insets(32));
		container.setStyle(UIStyles.APP_BACKGROUND_STYLE);

		VBox introCard = buildLoginIntroCard();
		StackPane formStack = createLoginPanel();
		formStack.setMaxWidth(Double.MAX_VALUE);

		FlowPane layout = new FlowPane(32, 32);
		layout.setAlignment(javafx.geometry.Pos.CENTER);
		layout.setRowValignment(VPos.TOP);
		layout.setPrefWrapLength(900);
		layout.getChildren().addAll(introCard, formStack);
		FlowPane.setMargin(introCard, new Insets(16));
		FlowPane.setMargin(formStack, new Insets(16));

		var scroller = UIStyles.wrapInScroll(layout);
		scroller.setFitToHeight(true);
		scroller.setPadding(Insets.EMPTY);
		container.setCenter(scroller);
		return container;
	}

	private StackPane createLoginPanel() {
		StackPane formContainer = new StackPane();
		formContainer.setAlignment(javafx.geometry.Pos.TOP_LEFT);
		formContainer.setPrefWidth(440);
		formContainer.setMaxWidth(460);

		final VBox[] loginHolder = new VBox[1];
		final VBox[] registerHolder = new VBox[1];
		Runnable showLogin = () -> swapForms(loginHolder[0], registerHolder[0]);
		Runnable showRegister = () ->
			swapForms(registerHolder[0], loginHolder[0]);
		loginHolder[0] = buildLoginForm(showRegister);
		registerHolder[0] = buildRegisterForm(showLogin);
		formContainer.getChildren().addAll(registerHolder[0], loginHolder[0]);
		swapForms(loginHolder[0], registerHolder[0]);
		return formContainer;
	}

	private VBox buildLoginIntroCard() {
		Label headline = new Label("Plan with confidence");
		headline.setStyle(
			"-fx-text-fill: #111111; -fx-font-size: 18px; -fx-font-weight: bold;"
		);

		Label blurb = new Label(
			"Keep bookings, rooms, and attendance aligned from a single dashboard."
		);
		blurb.setStyle("-fx-text-fill: #333333; -fx-font-size: 12px;");
		blurb.setWrapText(true);
		blurb.setMaxWidth(280);

		Label pointOne = new Label("• Review upcoming schedules at a glance");
		Label pointTwo = new Label("• Coordinate rooms without conflicts");
		Label pointThree = new Label(
			"• Track invites, RSVPs, and audit trails"
		);
		for (Label point : List.of(pointOne, pointTwo, pointThree)) {
			point.setStyle("-fx-text-fill: #555555; -fx-font-size: 12px;");
			point.setWrapText(true);
		}

		Label footer = new Label("Sign in to stay on top of every booking.");
		footer.setStyle("-fx-text-fill: #333333; -fx-font-size: 12px;");
		footer.setWrapText(true);

		Image logoImage = new Image(
			Objects.requireNonNull(
				SchedulerLoginView.class.getResource("/images/logo-dark.png")
			).toExternalForm()
		);
		ImageView logoView = new ImageView(logoImage);
		logoView.setFitWidth(180);
		logoView.setPreserveRatio(true);
		logoView.setSmooth(true);

		VBox content = new VBox(
			16,
			headline,
			blurb,
			pointOne,
			pointTwo,
			pointThree,
			footer
		);
		content.setFillWidth(true);

		VBox card = UIStyles.createCardWithHeader(logoView, content);
		card.setPrefWidth(340);
		card.setMaxWidth(360);
		return card;
	}

	private VBox buildLoginForm(Runnable showRegister) {
		final String baseFieldStyle =
			"-fx-font-size: 14px; -fx-padding: 12; -fx-border-color: #111111; " +
			"-fx-border-width: 1; -fx-background-color: #ffffff; -fx-background-radius: 0; -fx-border-radius: 0;";
		final String focusFieldStyle =
			"-fx-font-size: 14px; -fx-padding: 12; -fx-border-color: #000000; " +
			"-fx-border-width: 2; -fx-background-color: #f7f7f7; -fx-background-radius: 0; -fx-border-radius: 0;";
		final String errorFieldStyle =
			"-fx-font-size: 14px; -fx-padding: 12; -fx-border-color: #b3261e; " +
			"-fx-border-width: 1.5; -fx-background-color: #ffffff; -fx-background-radius: 0; -fx-border-radius: 0;";

		Label subtitle = new Label("Access your schedules and notifications.");
		subtitle.setStyle("-fx-text-fill: #333333; -fx-font-size: 12px;");
		subtitle.setWrapText(true);

		Label usernameLabel = new Label("Username or email");
		usernameLabel.setStyle(
			"-fx-text-fill: #555555; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		TextField usernameField = new TextField();
		usernameField.setPromptText("Enter your username or email");
		usernameField.setStyle(baseFieldStyle);
		usernameField.setPrefHeight(44);
		usernameField.setMaxWidth(Double.MAX_VALUE);
		VBox usernameGroup = new VBox(6, usernameLabel, usernameField);
		usernameGroup.setFillWidth(true);

		Label passwordLabel = new Label("Password");
		passwordLabel.setStyle(
			"-fx-text-fill: #555555; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText("Enter your password");
		passwordField.setStyle(baseFieldStyle);
		passwordField.setPrefHeight(44);
		passwordField.setMaxWidth(Double.MAX_VALUE);
		VBox passwordGroup = new VBox(6, passwordLabel, passwordField);
		passwordGroup.setFillWidth(true);

		VBox inputSection = new VBox(12, usernameGroup, passwordGroup);
		inputSection.setFillWidth(true);

		Button loginButton = new Button("Sign In");
		loginButton.setDefaultButton(true);
		loginButton.setStyle(
			"-fx-background-color: #111111; -fx-text-fill: #ffffff; -fx-font-size: 14px; " +
			"-fx-font-weight: bold; -fx-padding: 12; -fx-background-radius: 0;"
		);
		loginButton.setMaxWidth(Double.MAX_VALUE);

		Button registerButton = new Button("Create an account");
		registerButton.setStyle(
			"-fx-background-color: transparent; -fx-border-color: #111111; -fx-border-width: 1; " +
			"-fx-text-fill: #111111; -fx-font-size: 14px; -fx-padding: 12; -fx-background-radius: 0; -fx-border-radius: 0;"
		);
		registerButton.setMaxWidth(Double.MAX_VALUE);
		registerButton.setFocusTraversable(false);

		Label feedback = new Label();
		feedback.setStyle("-fx-text-fill: #b3261e; -fx-font-size: 12px;");
		feedback.setWrapText(true);

		Label bottomText = new Label(
			"Need an account? Create one to start booking rooms."
		);
		bottomText.setStyle("-fx-text-fill: #666666; -fx-font-size: 12px;");
		bottomText.setWrapText(true);

		loginButton.setOnAction(event -> {
			String username = usernameField.getText().trim();
			String password = passwordField.getText();
			Optional<User> authenticated = schedulerSystem.authenticate(
				username,
				password
			);
			if (authenticated.isPresent()) {
				feedback.setText("");
				usernameField.setStyle(baseFieldStyle);
				passwordField.setStyle(baseFieldStyle);
				onAuthenticated.accept(
					new AuthenticationResult(authenticated.get(), false)
				);
			} else {
				feedback.setText("Invalid credentials. Please try again.");
				usernameField.setStyle(errorFieldStyle);
				passwordField.setStyle(errorFieldStyle);
			}
		});

		registerButton.setOnAction(event -> {
			feedback.setText("");
			usernameField.setStyle(baseFieldStyle);
			passwordField.setStyle(baseFieldStyle);
			usernameField.clear();
			passwordField.clear();
			showRegister.run();
		});

		usernameField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					usernameField.setStyle(focusFieldStyle);
					feedback.setText("");
				} else {
					usernameField.setStyle(
						feedback.getText().isEmpty()
							? baseFieldStyle
							: errorFieldStyle
					);
				}
			});

		passwordField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					passwordField.setStyle(focusFieldStyle);
					feedback.setText("");
				} else {
					passwordField.setStyle(
						feedback.getText().isEmpty()
							? baseFieldStyle
							: errorFieldStyle
					);
				}
			});

		VBox formContent = new VBox(
			18,
			subtitle,
			inputSection,
			loginButton,
			registerButton,
			feedback,
			bottomText
		);
		formContent.setFillWidth(true);

		VBox card = UIStyles.createCard("Sign In", formContent);
		card.setPrefWidth(420);
		card.setMaxWidth(420);
		return card;
	}

	private VBox buildRegisterForm(Runnable showLogin) {
		final String baseFieldStyle =
			"-fx-font-size: 14px; -fx-padding: 12; -fx-border-color: #111111; " +
			"-fx-border-width: 1; -fx-background-color: #ffffff; -fx-background-radius: 0; -fx-border-radius: 0;";
		final String focusFieldStyle =
			"-fx-font-size: 14px; -fx-padding: 12; -fx-border-color: #000000; " +
			"-fx-border-width: 2; -fx-background-color: #f7f7f7; -fx-background-radius: 0; -fx-border-radius: 0;";
		final String errorFieldStyle =
			"-fx-font-size: 14px; -fx-padding: 12; -fx-border-color: #b3261e; " +
			"-fx-border-width: 1.5; -fx-background-color: #ffffff; -fx-background-radius: 0; -fx-border-radius: 0;";

		Label subtitle = new Label(
			"Create a guest account to start scheduling."
		);
		subtitle.setStyle("-fx-text-fill: #333333; -fx-font-size: 12px;");
		subtitle.setWrapText(true);

		Label usernameLabel = new Label("Username");
		usernameLabel.setStyle(
			"-fx-text-fill: #555555; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		TextField usernameField = new TextField();
		usernameField.setPromptText("Choose a username");
		usernameField.setStyle(baseFieldStyle);
		usernameField.setPrefHeight(44);
		usernameField.setMaxWidth(Double.MAX_VALUE);
		VBox usernameGroup = new VBox(6, usernameLabel, usernameField);
		usernameGroup.setFillWidth(true);

		Label passwordLabel = new Label("Password");
		passwordLabel.setStyle(
			"-fx-text-fill: #555555; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText("Create a password");
		passwordField.setStyle(baseFieldStyle);
		passwordField.setPrefHeight(44);
		passwordField.setMaxWidth(Double.MAX_VALUE);
		VBox passwordGroup = new VBox(6, passwordLabel, passwordField);
		passwordGroup.setFillWidth(true);

		Label confirmLabel = new Label("Confirm password");
		confirmLabel.setStyle(
			"-fx-text-fill: #555555; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		PasswordField confirmField = new PasswordField();
		confirmField.setPromptText("Re-enter your password");
		confirmField.setStyle(baseFieldStyle);
		confirmField.setPrefHeight(44);
		confirmField.setMaxWidth(Double.MAX_VALUE);
		VBox confirmGroup = new VBox(6, confirmLabel, confirmField);
		confirmGroup.setFillWidth(true);

		VBox inputSection = new VBox(
			12,
			usernameGroup,
			passwordGroup,
			confirmGroup
		);
		inputSection.setFillWidth(true);

		Button createAccountButton = new Button("Create Account");
		createAccountButton.setDefaultButton(true);
		createAccountButton.setStyle(
			"-fx-background-color: #111111; -fx-text-fill: #ffffff; -fx-font-size: 14px; " +
			"-fx-font-weight: bold; -fx-padding: 12; -fx-background-radius: 0;"
		);
		createAccountButton.setMaxWidth(Double.MAX_VALUE);

		Button backToLoginButton = new Button("Back to sign in");
		backToLoginButton.setStyle(
			"-fx-background-color: transparent; -fx-border-color: #111111; -fx-border-width: 1; " +
			"-fx-text-fill: #111111; -fx-font-size: 14px; -fx-padding: 12; -fx-background-radius: 0; -fx-border-radius: 0;"
		);
		backToLoginButton.setMaxWidth(Double.MAX_VALUE);
		backToLoginButton.setFocusTraversable(false);

		Label feedback = new Label();
		feedback.setStyle("-fx-text-fill: #b3261e; -fx-font-size: 12px;");
		feedback.setWrapText(true);

		Label bottomText = new Label(
			"Already registered? Sign in with your credentials."
		);
		bottomText.setStyle("-fx-text-fill: #666666; -fx-font-size: 12px;");
		bottomText.setWrapText(true);

		createAccountButton.setOnAction(event -> {
			try {
				String username = usernameField.getText().trim();
				String password = passwordField.getText();
				String confirm = confirmField.getText();
				if (username.isEmpty()) {
					throw new IllegalArgumentException("Username is required");
				}
				if (password.isEmpty()) {
					throw new IllegalArgumentException("Password is required");
				}
				if (!password.equals(confirm)) {
					throw new IllegalArgumentException(
						"Passwords do not match"
					);
				}
				User created = schedulerSystem.registerGuest(
					username,
					password
				);
				onAuthenticated.accept(new AuthenticationResult(created, true));
				feedback.setText("");
			} catch (RuntimeException ex) {
				feedback.setText(ex.getMessage());
				usernameField.setStyle(errorFieldStyle);
				passwordField.setStyle(errorFieldStyle);
				confirmField.setStyle(errorFieldStyle);
			}
		});

		backToLoginButton.setOnAction(event -> {
			feedback.setText("");
			usernameField.setStyle(baseFieldStyle);
			passwordField.setStyle(baseFieldStyle);
			confirmField.setStyle(baseFieldStyle);
			usernameField.clear();
			passwordField.clear();
			confirmField.clear();
			showLogin.run();
		});

		usernameField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					usernameField.setStyle(focusFieldStyle);
					feedback.setText("");
				} else {
					usernameField.setStyle(
						feedback.getText().isEmpty()
							? baseFieldStyle
							: errorFieldStyle
					);
				}
			});

		passwordField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					passwordField.setStyle(focusFieldStyle);
					feedback.setText("");
				} else {
					passwordField.setStyle(
						feedback.getText().isEmpty()
							? baseFieldStyle
							: errorFieldStyle
					);
				}
			});

		confirmField
			.focusedProperty()
			.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					confirmField.setStyle(focusFieldStyle);
					feedback.setText("");
				} else {
					confirmField.setStyle(
						feedback.getText().isEmpty()
							? baseFieldStyle
							: errorFieldStyle
					);
				}
			});

		VBox formContent = new VBox(
			18,
			subtitle,
			inputSection,
			createAccountButton,
			backToLoginButton,
			feedback,
			bottomText
		);
		formContent.setFillWidth(true);

		VBox card = UIStyles.createCard("Create Account", formContent);
		card.setPrefWidth(420);
		card.setMaxWidth(420);
		return card;
	}

	private void swapForms(Node toShow, Node toHide) {
		if (toShow != null) {
			toShow.setVisible(true);
			toShow.setManaged(true);
		}
		if (toHide != null) {
			toHide.setVisible(false);
			toHide.setManaged(false);
		}
	}
}
