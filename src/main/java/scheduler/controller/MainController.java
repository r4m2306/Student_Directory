package scheduler.controller;

import java.io.IOException;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

public class MainController {

	@FXML
	private BorderPane mainLayout;

	@FXML
	private Button dashboardButton;

	@FXML
	private Button schedulingButton;

	@FXML
	private Button classroomsButton;

	@FXML
	private Button coursesButton;

	@FXML
	private Button sectionsButton;

	@FXML
	private Button studentsButton;

	private List<Button> navButtons;

	@FXML
	public void initialize() {
		navButtons = List.of(
			dashboardButton,
			schedulingButton,
			classroomsButton,
			coursesButton,
			sectionsButton,
			studentsButton
		);
		showDashboard(null);
	}

	@FXML
	void showDashboard(ActionEvent event) {
		setActiveNav(dashboardButton);
		loadView("DashboardView");
	}

	@FXML
	void showClassrooms(ActionEvent event) {
		setActiveNav(classroomsButton);
		loadView("ClassroomView");
	}

	@FXML
	void showCourses(ActionEvent event) {
		setActiveNav(coursesButton);
		loadView("CourseView");
	}

	@FXML
	void showSections(ActionEvent event) {
		setActiveNav(sectionsButton);
		loadView("SectionView");
	}

	@FXML
	void showStudents(ActionEvent event) {
		setActiveNav(studentsButton);
		loadView("StudentView");
	}

	@FXML
	void showScheduler(ActionEvent event) {
		setActiveNav(schedulingButton);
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

	private void setActiveNav(Button activeButton) {
		if (navButtons == null) {
			return;
		}
		navButtons.forEach(btn ->
			btn.getStyleClass().remove("nav-button-active")
		);
		if (
			activeButton != null &&
			!activeButton.getStyleClass().contains("nav-button-active")
		) {
			activeButton.getStyleClass().add("nav-button-active");
		}
	}
}
