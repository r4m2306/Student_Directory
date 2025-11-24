package scheduler.controller;

import java.io.IOException;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.BorderPane;

public class MainController {

	@FXML
	private BorderPane mainLayout;

	@FXML
	public void initialize() {
		showScheduler(null);
	}

	@FXML
	void showClassrooms(ActionEvent event) {
		loadView("ClassroomView");
	}

	@FXML
	void showCourses(ActionEvent event) {
		loadView("CourseView");
	}

	@FXML
	void showSections(ActionEvent event) {
		loadView("SectionView");
	}

	@FXML
	void showStudents(ActionEvent event) {
		loadView("StudentView");
	}

	@FXML
	void showScheduler(ActionEvent event) {
		loadView("SchedulerView");
	}

	private void loadView(String fxml) {
		try {
			FXMLLoader loader = new FXMLLoader(
				getClass().getResource("/view/" + fxml + ".fxml")
			);
			Parent view = loader.load();
			mainLayout.setCenter(view);
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
