package scheduler.ui;

import java.util.Objects;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import scheduler.service.Database;
import scheduler.service.SchedulerSystem;
import scheduler.user.User;
import scheduler.util.Logger;

/**
 * JavaFX entry point that swaps between login and dashboard views.
 */
public final class SchedulerApp extends Application {

	private static final Logger LOG = Logger.forClass(SchedulerApp.class);

	private SchedulerSystem schedulerSystem;
	private Stage primaryStage;
	private Scene primaryScene;
	private User currentUser;

	@Override
	public void start(Stage stage) {
		schedulerSystem = new SchedulerSystem(new Database());
		primaryStage = stage;
		primaryStage.setTitle("jikan — Scheduler System");
		primaryStage.setMinWidth(1440);
		primaryStage.setMinHeight(1000);
		loadWindowIcon();

		showSplashThenLogin();
		primaryStage.show();
	}

	private void loadWindowIcon() {
		try {
			Image windowIcon = new Image(
				getClass().getResourceAsStream("/images/icons/calendar.png")
			);
			primaryStage.getIcons().add(windowIcon);
		} catch (Exception ex) {
			LOG.warn("Could not load window icon: %s", ex.getMessage());
		}
	}

	private void showSplashThenLogin() {
		Parent splashRoot = buildSplashRoot();
		setSceneRoot(splashRoot);
		PauseTransition delay = new PauseTransition(Duration.seconds(2.4));
		delay.setOnFinished(event -> showLogin());
		delay.play();
	}

	private void showLogin() {
		SchedulerLoginView loginView = new SchedulerLoginView(
			schedulerSystem,
			result -> {
				currentUser = result.user();
				showMainView(result.newlyRegistered());
			}
		);
		setSceneRoot(loginView.getRoot());
	}

	private void showMainView(boolean newlyRegistered) {
		SchedulerMainView mainView = new SchedulerMainView(
			schedulerSystem,
			primaryStage,
			currentUser,
			this::handleLogout
		);
		setSceneRoot(mainView.getRoot());
		if (newlyRegistered) {
			mainView.setStatus(
				"Account created. Logged in as " + currentUser.getUsername()
			);
		} else {
			mainView.setStatus("Logged in as " + currentUser.getUsername());
		}
	}

	private void handleLogout() {
		currentUser = null;
		showLogin();
	}

	private Parent buildSplashRoot() {
		StackPane container = new StackPane();
		container.setStyle("-fx-background-color: #ffffff;");

		Image logoImage = new Image(
			Objects.requireNonNull(
				SchedulerApp.class.getResource("/images/logo.png")
			).toExternalForm()
		);
		ImageView logoView = new ImageView(logoImage);
		logoView.setFitWidth(260);
		logoView.setPreserveRatio(true);
		logoView.setSmooth(true);

		VBox content = new VBox(18, logoView);
		content.setAlignment(Pos.CENTER);

		container.getChildren().add(content);
		StackPane.setAlignment(content, Pos.CENTER);
		return container;
	}

	private void setSceneRoot(Parent root) {
		if (primaryScene == null) {
			primaryScene = new Scene(root, 1180, 720);
			primaryStage.setScene(primaryScene);
		} else {
			primaryScene.setRoot(root);
		}
	}

	public static void main(String[] args) {
		launch(args);
	}
}
