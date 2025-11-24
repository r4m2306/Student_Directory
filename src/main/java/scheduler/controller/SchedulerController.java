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
import scheduler.dao.ClassroomDAO;
import scheduler.dao.SectionDAO;
import scheduler.model.Classroom;
import scheduler.model.Schedule;
import scheduler.model.Section;
import scheduler.service.ScheduleService;
import scheduler.service.ValidationResult;

public class SchedulerController {

	@FXML
	private ListView<Section> sectionListView;

	@FXML
	private TabPane dayTabPane;

	@FXML
	private GridPane gridMonday, gridTuesday, gridWednesday, gridThursday, gridFriday;

	private final ScheduleService scheduleService = new ScheduleService();
	private final ClassroomDAO classroomDAO = new ClassroomDAO();
	private final SectionDAO sectionDAO = new SectionDAO();
	private final Map<Integer, Section> sectionMap = new HashMap<>();

	private List<Classroom> classrooms;
	private final int START_HOUR = 7;
	private final int END_HOUR = 19;
	private final int INTERVAL_MINUTES = 15;

	@FXML
	public void initialize() {
		loadSections();
		loadClassroomsAndBuildGrids();
	}

	private void loadSections() {
		try {
			List<Section> sections = sectionDAO.findAll();
			sectionMap.clear();
			for (Section s : sections) {
				sectionMap.put(s.getId(), s);
			}
			sectionListView.setItems(
				FXCollections.observableArrayList(sections)
			);

			sectionListView.setCellFactory(param ->
				new ListCell<Section>() {
					@Override
					protected void updateItem(Section item, boolean empty) {
						super.updateItem(item, empty);
						if (empty || item == null) {
							setText(null);
						} else {
							setText(item.toString());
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
				event.acceptTransferModes(TransferMode.COPY);

				int sectionId = Integer.parseInt(
					event.getDragboard().getString()
				);
				Section section = sectionMap.get(sectionId);
				int duration = section != null
					? section.getDurationMinutes()
					: 60;
				int endTime = startTime + duration;

				ValidationResult result = scheduleService.validatePlacement(
					sectionId,
					classroomId,
					dayOfWeek,
					startTime,
					endTime
				);

				cell.getStyleClass().removeAll("drag-valid", "drag-conflict");
				if (result == ValidationResult.SUCCESS) {
					cell.getStyleClass().add("drag-valid");
				} else {
					cell.getStyleClass().add("drag-conflict");
				}
			}
			event.consume();
		});

		cell.setOnDragExited(event -> {
			cell.getStyleClass().removeAll("drag-valid", "drag-conflict");
			event.consume();
		});

		cell.setOnDragDropped(event -> {
			Dragboard db = event.getDragboard();
			boolean success = false;
			if (db.hasString()) {
				int sectionId = Integer.parseInt(db.getString());
				Section section = sectionMap.get(sectionId);
				int duration = section != null
					? section.getDurationMinutes()
					: 60;
				int endTime = startTime + duration;

				ValidationResult result = scheduleService.validatePlacement(
					sectionId,
					classroomId,
					dayOfWeek,
					startTime,
					endTime
				);

				if (result == ValidationResult.SUCCESS) {
					try {
						scheduleService.createSchedule(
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

			// Clear existing schedule blocks (but keep grid structure)
			// This is tricky with GridPane. Easier to rebuild or manage a layer on top.
			// For simplicity, let's rebuild the grids.
			// But rebuilding is expensive.
			// Let's just clear the "schedule-block" nodes.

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
		block.getChildren().add(new Label(schedule.getSection().getName()));
		block
			.getChildren()
			.add(
				new Label(
					formatTime(schedule.getStartTime()) +
					" - " +
					formatTime(schedule.getEndTime())
				)
			);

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

		grid.add(block, colIndex, startRow, 1, rowSpan);
	}

	private String formatTime(int minutes) {
		int h = minutes / 60;
		int m = minutes % 60;
		return String.format("%02d:%02d", h, m);
	}
}
