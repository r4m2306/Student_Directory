package scheduler.app;

import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import scheduler.db.DatabaseManager;
import scheduler.service.SessionManager;

public class App extends Application {

	private static Scene scene;
	private static Stage primaryStage;

	@Override
	public void start(Stage stage) throws IOException {
		primaryStage = stage;
		
		// Initialize Database
		DatabaseManager.initialize();

		// Start with login screen
		scene = new Scene(loadFXML("LoginView"), 400, 450);
		scene
			.getStylesheets()
			.add(App.class.getResource("/styles/styles.css").toExternalForm());

		stage.setTitle("CT - Hardware Store Management System");
		stage.setScene(scene);
		stage.show();
	}

	public static void setRoot(String fxml) throws IOException {
		Parent root = loadFXML(fxml);
		scene.setRoot(root);
		
		// Adjust window size based on view
		if ("LoginView".equals(fxml)) {
			primaryStage.setWidth(400);
			primaryStage.setHeight(450);
			primaryStage.setTitle("jikan - School Scheduler");
		} else if ("MainView".equals(fxml)) {
			primaryStage.setWidth(1024);
			primaryStage.setHeight(768);
			String userName = SessionManager.getInstance().getCurrentUserDisplayName();
			primaryStage.setTitle("jikan - School Scheduler - " + userName);
		}
		primaryStage.centerOnScreen();
	}

	private static Parent loadFXML(String fxml) throws IOException {
		FXMLLoader fxmlLoader = new FXMLLoader(
			App.class.getResource("/view/" + fxml + ".fxml")
		);
		return fxmlLoader.load();
	}

	public static void main(String[] args) {
		String asciiArt =
		"""


    d8b d8b  888                        
    Y8P Y8P  888                        
             888                        
    8888 888 888  888  8888b.  88888b.  
    "888 888 888 .88P     "88b 888 "88b 
     888 888 888888K  .d888888 888  888 
     888 888 888 "88b 888  888 888  888 
     888 888 888  888 "Y888888 888  888 
     888                                
    d88P                                
  888P"    

		""";
		System.out.println(asciiArt);

		String authors = 
		"""
Authors:
 - CADAVEZ, RAISEN V.
 - DASILLO, JERALD A.
 - TINDOY, RHAMMZTHIENNE R.

Submitted to:
 MR. FRANCIS JADE M. SOLOMON
 STI College Davao


		""";
		System.out.println(authors);

		launch();
	}
}
