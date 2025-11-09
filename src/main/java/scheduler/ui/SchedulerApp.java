package scheduler.ui;

import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import scheduler.persistence.FileManager;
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
		schedulerSystem = new SchedulerSystem(new FileManager());
		primaryStage = stage;
		primaryStage.setTitle("Scheduler System");
		primaryStage.setMinWidth(1440);
		primaryStage.setMinHeight(1000);
		loadWindowIcon();

		showLogin();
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
