package scheduler.controller;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.util.Callback;
import scheduler.dao.ClassroomDAO;
import scheduler.dao.CourseDAO;
import scheduler.dao.SectionDAO;
import scheduler.model.Classroom;
import scheduler.model.Course;
import scheduler.model.Schedule;
import scheduler.model.Section;
import scheduler.service.ScheduleService;
import scheduler.service.ValidationResult;

public class SchedulerController {

	@FXML
	private ListView<Course> courseListView;

	@FXML
	private ComboBox<Section> sectionComboBox;

	@FXML
	private TextField searchField;

	@FXML
	private TabPane dayTabPane;

	@FXML
	private GridPane gridMonday, gridTuesday, gridWednesday, gridThursday, gridFriday;

	private Tooltip activeDragTooltip;

	private final ScheduleService scheduleService = new ScheduleService();
	private final ClassroomDAO classroomDAO = new ClassroomDAO();
	private final CourseDAO courseDAO = new CourseDAO();
	private final SectionDAO sectionDAO = new SectionDAO();
	private final Map<Integer, Course> courseMap = new HashMap<>();

	private List<Classroom> classrooms;
	private final int START_HOUR = 7;
	private final int END_HOUR = 19;
	private final int INTERVAL_MINUTES = 15;

	@FXML
	public void initialize() {
		loadCourses();
		loadSections();
		loadClassroomsAndBuildGrids();

		searchField
			.textProperty()
			.addListener((observable, oldValue, newValue) -> {
				filterCourses(newValue);
			});

		sectionComboBox.setOnAction(e -> {});
	}

	private void loadCourses() {
		try {
			List<Course> courses = courseDAO.findAll();
			courseMap.clear();
			for (Course c : courses) {
				courseMap.put(c.getId(), c);
			}
			courseListView.setItems(FXCollections.observableArrayList(courses));

			courseListView.setCellFactory(param ->
				new ListCell<Course>() {
					@Override
					protected void updateItem(Course item, boolean empty) {
						super.updateItem(item, empty);
						if (empty || item == null) {
							setText(null);
							setStyle("");
						} else {
							setText(item.toString());
							// Show color indicator
							if (item.getColor() != null) {
								setStyle(
									"-fx-border-color: " +
									item.getColor() +
									"; -fx-border-width: 0 0 0 5;"
								);
							}

							setOnDragDetected(event -> {
								Dragboard db = startDragAndDrop(
									TransferMode.COPY
								);
								ClipboardContent content =
									new ClipboardContent();
								content.putString(String.valueOf(item.getId()));
								db.setContent(content);
								event.consume();
							});
						}
					}
				}
			);
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

	private void loadSections() {
		try {
			List<Section> sections = sectionDAO.findAll();
			sectionComboBox.setItems(
				FXCollections.observableArrayList(sections)
			);
			if (!sections.isEmpty()) {
				sectionComboBox.getSelectionModel().selectFirst();
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

	private void filterCourses(String query) {
		if (query == null || query.isEmpty()) {
			courseListView.setItems(
				FXCollections.observableArrayList(courseMap.values())
			);
			return;
		}

		List<Course> filtered = courseMap
			.values()
			.stream()
			.filter(c -> c.getName().toLowerCase().contains(query.toLowerCase())
			)
			.toList();
		courseListView.setItems(FXCollections.observableArrayList(filtered));
	}

	private void loadClassroomsAndBuildGrids() {
		try {
			classrooms = classroomDAO.findAll();
			buildGrid(gridMonday, 1);
			buildGrid(gridTuesday, 2);
			buildGrid(gridWednesday, 3);
			buildGrid(gridThursday, 4);
			buildGrid(gridFriday, 5);

			refreshSchedules();
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

	private void buildGrid(GridPane grid, int dayOfWeek) {
		grid.getChildren().clear();
		grid.getColumnConstraints().clear();
		grid.getRowConstraints().clear();

		if (classrooms.isEmpty()) {
			grid.add(
				new Label(
					"No classrooms defined. Go to Manage > Classrooms to add some."
				),
				0,
				0
			);
			return;
		}

		// Header Row (Classrooms)
		grid.add(new Label("Time"), 0, 0);
		for (int i = 0; i < classrooms.size(); i++) {
			Label label = new Label(
				classrooms.get(i).getName() +
				"\n(" +
				classrooms.get(i).getCapacity() +
				")"
			);
			label.getStyleClass().add("header-label");
			grid.add(label, i + 1, 0);
			GridPane.setHalignment(label, HPos.CENTER);

			ColumnConstraints col = new ColumnConstraints();
			col.setPercentWidth(100.0 / (classrooms.size() + 1));
			grid.getColumnConstraints().add(col);
		}
		// Time column constraint
		grid.getColumnConstraints().add(0, new ColumnConstraints(60)); // Fixed width for time

		// Time Rows
		int row = 1;
		for (int h = START_HOUR; h < END_HOUR; h++) {
			for (int m = 0; m < 60; m += INTERVAL_MINUTES) {
				String timeStr = String.format("%02d:%02d", h, m);
				Label timeLabel = new Label(timeStr);
				timeLabel.setPadding(new javafx.geometry.Insets(2));
				grid.add(timeLabel, 0, row);
				GridPane.setHalignment(timeLabel, HPos.RIGHT);

				// Cells
				for (int col = 0; col < classrooms.size(); col++) {
					Pane cell = new Pane();
					cell.getStyleClass().add("schedule-cell");
					cell.setPrefHeight(30);

					int classroomId = classrooms.get(col).getId();
					int startTime = h * 60 + m;

					setupDropTarget(cell, classroomId, dayOfWeek, startTime);

					grid.add(cell, col + 1, row);
				}
				row++;
			}
		}
	}

	private String getErrorMessage(ValidationResult result) {
		switch (result) {
			case ROOM_OCCUPIED:
				return "Room is already occupied at this time.";
			case SECTION_BUSY:
				return "Section (Group) has another class at this time.";
			case CAPACITY_EXCEEDED:
				return "Room capacity is too small for this course.";
			case INSTRUCTOR_BUSY:
				return "Instructor is teaching another class at this time.";
			case ROOM_TYPE_MISMATCH:
				return "Room type does not match course requirements.";
			case INVALID_TIME:
				return "Invalid time slot.";
			case DATABASE_ERROR:
				return "Database error occurred.";
			default:
				return "Invalid placement.";
		}
	}

	private void setupDropTarget(
		Pane cell,
		int classroomId,
		int dayOfWeek,
		int startTime
	) {
		cell.setOnDragOver(event -> {
			if (
				event.getGestureSource() != cell &&
				event.getDragboard().hasString()
			) {
				event.acceptTransferModes(TransferMode.COPY, TransferMode.MOVE);

				String dragString = event.getDragboard().getString();
				int courseId;
				int excludeScheduleId = -1;
				int sectionId = -1;

				// Check if a section is selected in the ComboBox
				Section selectedSection = sectionComboBox.getValue();
				if (selectedSection != null) {
					sectionId = selectedSection.getId();
				} else {
					// Cannot schedule without a section
					// Maybe show tooltip?
					return;
				}

				if (dragString.startsWith("MOVE:")) {
					String[] parts = dragString.split(":");
					excludeScheduleId = Integer.parseInt(parts[1]);
					courseId = Integer.parseInt(parts[2]);
					// If moving, we should probably keep the original sectionId?
					// Or do we re-assign to the currently selected section?
					// Let's assume we keep the original sectionId if it's a move.
					// But we don't have it in the drag string.
					// Let's add it to the drag string.
					if (parts.length > 3) {
						sectionId = Integer.parseInt(parts[3]);
					}
				} else {
					courseId = Integer.parseInt(dragString);
				}

				Course course = courseMap.get(courseId);
				int duration = 60; // Default duration
				int endTime = startTime + duration;

				ValidationResult result = scheduleService.validatePlacement(
					courseId,
					sectionId,
					classroomId,
					dayOfWeek,
					startTime,
					endTime,
					excludeScheduleId
				);

				cell.getStyleClass().removeAll("drag-valid", "drag-conflict");
				if (result == ValidationResult.SUCCESS) {
					cell.getStyleClass().add("drag-valid");
					if (activeDragTooltip != null) {
						activeDragTooltip.hide();
					}
				} else {
					cell.getStyleClass().add("drag-conflict");
					if (activeDragTooltip == null) {
						activeDragTooltip = new Tooltip();
					}
					activeDragTooltip.setText(getErrorMessage(result));
					if (!activeDragTooltip.isShowing()) {
						activeDragTooltip.show(
							cell,
							event.getScreenX() + 15,
							event.getScreenY() + 15
						);
					} else {
						activeDragTooltip.setX(event.getScreenX() + 15);
						activeDragTooltip.setY(event.getScreenY() + 15);
					}
				}
			}
			event.consume();
		});

		cell.setOnDragExited(event -> {
			cell.getStyleClass().removeAll("drag-valid", "drag-conflict");
			if (activeDragTooltip != null) {
				activeDragTooltip.hide();
			}
			event.consume();
		});

		cell.setOnDragDropped(event -> {
			if (activeDragTooltip != null) {
				activeDragTooltip.hide();
			}
			Dragboard db = event.getDragboard();
			boolean success = false;
			if (db.hasString()) {
				String dragString = db.getString();
				int courseId;
				int excludeScheduleId = -1;
				int sectionId = -1;
				boolean isMove = false;

				Section selectedSection = sectionComboBox.getValue();
				if (selectedSection != null) {
					sectionId = selectedSection.getId();
				}

				if (dragString.startsWith("MOVE:")) {
					String[] parts = dragString.split(":");
					excludeScheduleId = Integer.parseInt(parts[1]);
					courseId = Integer.parseInt(parts[2]);
					if (parts.length > 3) {
						sectionId = Integer.parseInt(parts[3]);
					}
					isMove = true;
				} else {
					courseId = Integer.parseInt(dragString);
				}

				if (sectionId == -1) {
					// Should not happen if dragOver prevented it, but just in case
					return;
				}

				Course course = courseMap.get(courseId);
				int duration = 60; // Default duration
				int endTime = startTime + duration;

				ValidationResult result = scheduleService.validatePlacement(
					courseId,
					sectionId,
					classroomId,
					dayOfWeek,
					startTime,
					endTime,
					excludeScheduleId
				);

				if (result == ValidationResult.SUCCESS) {
					try {
						if (isMove) {
							scheduleService.deleteSchedule(excludeScheduleId);
						}
						scheduleService.createSchedule(
							courseId,
							sectionId,
							classroomId,
							dayOfWeek,
							startTime,
							endTime
						);
						refreshSchedules();
						success = true;
					} catch (SQLException e) {
						e.printStackTrace();
					}
				}
			}
			event.setDropCompleted(success);
			event.consume();
		});
	}

	private void refreshSchedules() {
		try {
			List<Schedule> schedules = scheduleService.getAllSchedules();

			clearScheduleBlocks(gridMonday);
			clearScheduleBlocks(gridTuesday);
			clearScheduleBlocks(gridWednesday);
			clearScheduleBlocks(gridThursday);
			clearScheduleBlocks(gridFriday);

			for (Schedule s : schedules) {
				GridPane targetGrid = getGridForDay(s.getDayOfWeek());
				if (targetGrid != null) {
					addScheduleBlock(targetGrid, s);
				}
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

	private GridPane getGridForDay(int day) {
		switch (day) {
			case 1:
				return gridMonday;
			case 2:
				return gridTuesday;
			case 3:
				return gridWednesday;
			case 4:
				return gridThursday;
			case 5:
				return gridFriday;
			default:
				return null;
		}
	}

	private void clearScheduleBlocks(GridPane grid) {
		grid
			.getChildren()
			.removeIf(node -> node.getStyleClass().contains("schedule-block"));
	}

	private void addScheduleBlock(GridPane grid, Schedule schedule) {
		// Find column index for classroom
		int colIndex = -1;
		for (int i = 0; i < classrooms.size(); i++) {
			if (classrooms.get(i).getId() == schedule.getClassroomId()) {
				colIndex = i + 1;
				break;
			}
		}

		if (colIndex == -1) return;

		// Calculate row index and span
		int startRow =
			(schedule.getStartTime() - (START_HOUR * 60)) / INTERVAL_MINUTES +
			1;
		int durationMinutes = schedule.getEndTime() - schedule.getStartTime();
		int rowSpan = durationMinutes / INTERVAL_MINUTES;

		VBox block = new VBox();
		block.getStyleClass().add("schedule-block");

		// Apply color
		String color = schedule.getCourse().getColor();
		if (color != null && !color.isEmpty()) {
			block.setStyle(
				"-fx-background-color: " +
				color +
				"; -fx-border-color: derive(" +
				color +
				", -20%);"
			);
		}

		Label nameLabel = new Label(schedule.getCourse().getName());
		nameLabel.setWrapText(true);
		block.getChildren().add(nameLabel);

		// Add Section Name
		if (schedule.getSection() != null) {
			Label sectionLabel = new Label(schedule.getSection().getName());
			sectionLabel.setStyle("-fx-font-size: 9px;");
			block.getChildren().add(sectionLabel);
		}

		Label timeLabel = new Label(
			formatTime(schedule.getStartTime()) +
			" - " +
			formatTime(schedule.getEndTime())
		);
		block.getChildren().add(timeLabel);

		// Tooltip
		Tooltip tooltip = new Tooltip(
			"Course: " +
			schedule.getCourse().getName() +
			"\n" +
			"Section: " +
			(schedule.getSection() != null
					? schedule.getSection().getName()
					: "N/A") +
			"\n" +
			"Size: " +
			schedule.getCourse().getSize() +
			"\n" +
			"Room: " +
			classrooms.get(colIndex - 1).getName() +
			"\n" +
			"Time: " +
			formatTime(schedule.getStartTime()) +
			" - " +
			formatTime(schedule.getEndTime())
		);
		Tooltip.install(block, tooltip);

		// Drag to Move
		block.setOnDragDetected(event -> {
			// Only start drag if not resizing (check source or area)
			if (event.getY() > block.getHeight() - 10) return; // Bottom 10px for resize

			Dragboard db = block.startDragAndDrop(TransferMode.MOVE);
			ClipboardContent content = new ClipboardContent();
			// Format: MOVE:scheduleId:courseId:sectionId
			content.putString(
				"MOVE:" +
				schedule.getId() +
				":" +
				schedule.getCourse().getId() +
				":" +
				schedule.getSectionId()
			);
			db.setContent(content);
			event.consume();
		});

		block.setOnDragDone(event -> {
			if (event.getTransferMode() == TransferMode.MOVE) {}
			event.consume();
		});

		// Add delete button
		ContextMenu contextMenu = new ContextMenu();
		MenuItem deleteItem = new MenuItem("Delete");
		deleteItem.setOnAction(e -> {
			try {
				scheduleService.deleteSchedule(schedule.getId());
				refreshSchedules();
			} catch (SQLException ex) {
				ex.printStackTrace();
			}
		});
		contextMenu.getItems().add(deleteItem);
		block.setOnContextMenuRequested(e ->
			contextMenu.show(block, e.getScreenX(), e.getScreenY())
		);

		// Resize Handle
		Region resizeHandle = new Region();
		resizeHandle.setPrefHeight(5);
		resizeHandle.setMinHeight(5);
		resizeHandle.setMaxHeight(5);
		resizeHandle.setCursor(javafx.scene.Cursor.S_RESIZE);
		resizeHandle.setStyle("-fx-background-color: rgba(0,0,0,0.1);");
		VBox.setVgrow(resizeHandle, Priority.NEVER);
		// Push handle to bottom
		Region spacer = new Region();
		VBox.setVgrow(spacer, Priority.ALWAYS);
		block.getChildren().addAll(spacer, resizeHandle);

		// Re-implementing resize logic properly
		final double[] startY = new double[1];
		final int[] initialEndTime = new int[1];

		resizeHandle.setOnMousePressed(event -> {
			startY[0] = event.getScreenY();
			initialEndTime[0] = schedule.getEndTime();
			event.consume();
		});

		resizeHandle.setOnMouseDragged(event -> {
			double deltaY = event.getScreenY() - startY[0];
			int deltaMinutes = (int) (deltaY / 30) * INTERVAL_MINUTES; // 30px = 15min

			int newEndTime = initialEndTime[0] + deltaMinutes;
			// Snap to 15 min
			newEndTime =
				(Math.round(newEndTime / (float) INTERVAL_MINUTES)) *
				INTERVAL_MINUTES;

			if (newEndTime <= schedule.getStartTime()) {
				newEndTime = schedule.getStartTime() + INTERVAL_MINUTES;
			}
			if (newEndTime > (END_HOUR * 60)) {
				newEndTime = END_HOUR * 60;
			}

			// Update label for feedback
			timeLabel.setText(
				formatTime(schedule.getStartTime()) +
				" - " +
				formatTime(newEndTime)
			);

			// Update visual size (row span)
			int newDuration = newEndTime - schedule.getStartTime();
			int newRowSpan = newDuration / INTERVAL_MINUTES;
			GridPane.setRowSpan(block, newRowSpan);

			event.consume();
		});

		resizeHandle.setOnMouseReleased(event -> {
			double deltaY = event.getScreenY() - startY[0];
			int deltaMinutes = (int) (deltaY / 30) * INTERVAL_MINUTES;
			int newEndTime = initialEndTime[0] + deltaMinutes;
			newEndTime =
				(Math.round(newEndTime / (float) INTERVAL_MINUTES)) *
				INTERVAL_MINUTES;

			if (newEndTime <= schedule.getStartTime()) {
				newEndTime = schedule.getStartTime() + INTERVAL_MINUTES;
			}
			if (newEndTime > (END_HOUR * 60)) {
				newEndTime = END_HOUR * 60;
			}

			// Validate and Save
			ValidationResult result = scheduleService.validatePlacement(
				schedule.getCourseId(),
				schedule.getSectionId(),
				schedule.getClassroomId(),
				schedule.getDayOfWeek(),
				schedule.getStartTime(),
				newEndTime,
				schedule.getId()
			);

			if (result == ValidationResult.SUCCESS) {
				try {
					scheduleService.updateScheduleEndTime(
						schedule.getId(),
						newEndTime
					);
					refreshSchedules();
				} catch (SQLException e) {
					e.printStackTrace();
				}
			} else {
				// Revert
				refreshSchedules();
				// Show error
				Tooltip errorTooltip = new Tooltip(getErrorMessage(result));
				errorTooltip.show(
					block,
					event.getScreenX(),
					event.getScreenY()
				);
				// Hide after 2 seconds
				new java.util.Timer()
					.schedule(
						new java.util.TimerTask() {
							@Override
							public void run() {
								javafx.application.Platform.runLater(() ->
									errorTooltip.hide()
								);
							}
						},
						2000
					);
			}
			event.consume();
		});

		grid.add(block, colIndex, startRow, 1, rowSpan);
	}

	private String formatTime(int minutes) {
		int h = minutes / 60;
		int m = minutes % 60;
		return String.format("%02d:%02d", h, m);
	}
}
