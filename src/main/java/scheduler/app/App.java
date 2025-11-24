package scheduler.app;

import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import scheduler.db.DatabaseManager;

public class App extends Application {

	private static Scene scene;

	@Override
	public void start(Stage stage) throws IOException {
		// Initialize Database
		DatabaseManager.initialize();

		scene = new Scene(loadFXML("MainView"), 1024, 768);
		scene
			.getStylesheets()
			.add(App.class.getResource("/styles/styles.css").toExternalForm());

		stage.setTitle("School Scheduler");
		stage.setScene(scene);
		stage.show();
	}

	public static void setRoot(String fxml) throws IOException {
		scene.setRoot(loadFXML(fxml));
	}

	private static Parent loadFXML(String fxml) throws IOException {
		FXMLLoader fxmlLoader = new FXMLLoader(
			App.class.getResource("/view/" + fxml + ".fxml")
		);
		return fxmlLoader.load();
	}

	public static void main(String[] args) {
		launch();
	}
}
