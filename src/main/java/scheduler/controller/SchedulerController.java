package scheduler.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import scheduler.dao.ClassroomDAO;
import scheduler.dao.CourseDAO;
import scheduler.dao.SectionDAO;
import scheduler.model.Classroom;
import scheduler.model.Course;
import scheduler.model.Schedule;
import scheduler.model.Section;
import scheduler.service.Permissions;
import scheduler.service.ScheduleService;
import scheduler.service.SessionManager;
import scheduler.service.ValidationResult;

public class SchedulerController {

	@FXML
	private ListView<Course> courseListView;

	@FXML
	private ComboBox<Section> sectionComboBox;

	@FXML
	private Label headerLabel;

	@FXML
	private TextField searchField;

	@FXML
	private TabPane dayTabPane;

	@FXML
	private GridPane gridMonday, gridTuesday, gridWednesday, gridThursday, gridFriday, gridSaturday;

	private Tooltip activeDragTooltip;

	private ClipboardItem clipboard;

	private static class ClipboardItem {

		final int courseId;
		final int sectionId;
		final int duration;

		public ClipboardItem(int courseId, int sectionId, int duration) {
			this.courseId = courseId;
			this.sectionId = sectionId;
			this.duration = duration;
		}
	}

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

		updateHeaderLabel();

		searchField
			.textProperty()
			.addListener((observable, oldValue, newValue) -> {
				filterCourses(newValue);
			});

		sectionComboBox.setOnAction(e -> updateHeaderLabel());
	}

	private void updateHeaderLabel() {
		Section selected = sectionComboBox.getValue();
		if (headerLabel == null) return;
		if (selected != null) {
			headerLabel.setText("Schedule: " + selected.getName());
		} else {
			headerLabel.setText("Schedule");
		}
	}

	private void loadCourses() {
		try {
			List<Course> courses = courseDAO.findAll();
			courseMap.clear();
			for (Course c : courses) {
				courseMap.put(c.getId(), c);
			}
			courseListView.setItems(FXCollections.observableArrayList(courses));

			courseListView.setCellFactory(listView ->
				new ListCell<>() {
					@Override
					protected void updateItem(Course item, boolean empty) {
						super.updateItem(item, empty);
						if (empty || item == null) {
							setText(null);
							setGraphic(null);
							getStyleClass().remove("course-card");
						} else {
							// Build card-like content
							Label grip = new Label("⋮⋮");
							grip.getStyleClass().add("course-card-grip");

							Label title = new Label(item.getName());
							title.getStyleClass().add("course-card-title");

							String subtitleText = "";
							if (item.getInstructor() != null) {
								subtitleText = item
									.getInstructor()
									.getDisplayName();
							}
							if (subtitleText == null) {
								subtitleText = "";
							}

							if (item.getSize() > 0) {
								if (!subtitleText.isEmpty()) {
									subtitleText += " • ";
								}
								subtitleText += item.getSize() + " students";
							}
							Label subtitle = new Label(subtitleText);
							subtitle
								.getStyleClass()
								.add("course-card-subtitle");

							VBox textBox = new VBox(2, title, subtitle);

							HBox content = new HBox(8, grip, textBox);
							content.getStyleClass().add("course-card");
							setGraphic(content);
							setText(null);

							String color = item.getColor();
							if (color != null && !color.isEmpty()) {
								content.setStyle(
									"-fx-border-color: " +
									color +
									"; -fx-border-width: 0 0 0 4;"
								);
							}

							setOnDragDetected(event -> {
								if (
									!SessionManager.getInstance()
										.hasPermission(Permissions.SCHEDULE_ADD)
								) {
									return;
								}
								Dragboard db = startDragAndDrop(
									TransferMode.COPY
								);
								ClipboardContent dragContent =
									new ClipboardContent();
								dragContent.putString(
									String.valueOf(item.getId())
								);
								db.setContent(dragContent);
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
			buildGrid(gridSaturday, 6);

			refreshSchedules();
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

	private void buildGrid(GridPane grid, int dayOfWeek) {
		grid.getChildren().clear();
		grid.getColumnConstraints().clear();
		grid.getRowConstraints().clear();

		if (grid.getParent() instanceof ScrollPane) {
			((ScrollPane) grid.getParent()).setFitToWidth(true);
		}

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

		// Header Row (Classrooms) - left column just time background, no text label
		Pane timeHeader = new Pane();
		timeHeader.getStyleClass().add("time-header");
		grid.add(timeHeader, 0, 0);
		for (int i = 0; i < classrooms.size(); i++) {
			final Classroom classroom = classrooms.get(i);
			StackPane headerCell = new StackPane();
			headerCell.getStyleClass().add("header-cell");
			Label label = new Label(classroom.getName());
			label.getStyleClass().add("header-label");
			headerCell.getChildren().add(label);
			
			// Double-click to navigate to Classroom view
			headerCell.setOnMouseClicked(event -> {
				if (event.getClickCount() == 2 && event.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
					MainController mainController = MainController.getInstance();
					if (mainController != null) {
						mainController.navigateToClassroom(classroom.getId());
					}
					event.consume();
				}
			});
			
			grid.add(headerCell, i + 1, 0);

			ColumnConstraints col = new ColumnConstraints();
			col.setMinWidth(180);
			col.setHgrow(Priority.ALWAYS);
			grid.getColumnConstraints().add(col);
		}
		// Time column constraint
		ColumnConstraints timeCol = new ColumnConstraints(60);
		timeCol.setMinWidth(60);
		timeCol.setHgrow(Priority.NEVER);
		grid.getColumnConstraints().add(0, timeCol);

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
					if (col % 2 == 1) {
						cell.getStyleClass().add("room-alt-column");
					}
					cell.setPrefHeight(30);

					int classroomId = classrooms.get(col).getId();
					int startTime = h * 60 + m;

					setupDropTarget(cell, classroomId, dayOfWeek, startTime);

					ContextMenu contextMenu = new ContextMenu();
					MenuItem pasteItem = new MenuItem("Paste");
					pasteItem.setOnAction(e -> {
						if (clipboard != null) {
							int endTime = startTime + clipboard.duration;
							ValidationResult result =
								scheduleService.validatePlacement(
									clipboard.courseId,
									clipboard.sectionId,
									classroomId,
									dayOfWeek,
									startTime,
									endTime,
									-1
								);

							if (result == ValidationResult.SUCCESS) {
								try {
									scheduleService.createSchedule(
										clipboard.courseId,
										clipboard.sectionId,
										classroomId,
										dayOfWeek,
										startTime,
										endTime
									);
									refreshSchedules();
								} catch (SQLException ex) {
									ex.printStackTrace();
								}
							} else {
								Alert alert = new Alert(
									Alert.AlertType.WARNING
								);
								alert.setTitle("Paste Failed");
								alert.setHeaderText(null);
								alert.setContentText(getErrorMessage(result));
								alert.showAndWait();
							}
						}
					});
					contextMenu.getItems().add(pasteItem);

					cell.setOnContextMenuRequested(e -> {
						if (
							!SessionManager.getInstance()
								.hasPermission(Permissions.SCHEDULE_ADD)
						) {
							return;
						}
						pasteItem.setDisable(clipboard == null);
						contextMenu.show(cell, e.getScreenX(), e.getScreenY());
					});

					grid.add(cell, col + 1, row);
				}
				row++;
			}
		}
	}

	private List<Pane> getCells(
		GridPane grid,
		int col,
		int startRow,
		int rowSpan
	) {
		List<Pane> cells = new ArrayList<>();
		for (Node node : grid.getChildren()) {
			if (
				node instanceof Pane &&
				node.getStyleClass().contains("schedule-cell")
			) {
				Integer c = GridPane.getColumnIndex(node);
				Integer r = GridPane.getRowIndex(node);
				if (
					c != null &&
					r != null &&
					c == col &&
					r >= startRow &&
					r < startRow + rowSpan
				) {
					cells.add((Pane) node);
				}
			}
		}
		return cells;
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
				int duration = 60; // Default duration

				// Check if a section is selected in the ComboBox
				Section selectedSection = sectionComboBox.getValue();
				if (selectedSection != null) {
					sectionId = selectedSection.getId();
				}

				if (dragString.startsWith("MOVE:")) {
					if (
						!SessionManager.getInstance()
							.hasPermission(Permissions.SCHEDULE_EDIT)
					) {
						return;
					}
					String[] parts = dragString.split(":");
					excludeScheduleId = Integer.parseInt(parts[1]);
					courseId = Integer.parseInt(parts[2]);
					if (parts.length > 3) {
						sectionId = Integer.parseInt(parts[3]);
					}
					if (parts.length > 4) {
						duration = Integer.parseInt(parts[4]);
					}
				} else {
					if (
						!SessionManager.getInstance()
							.hasPermission(Permissions.SCHEDULE_ADD)
					) {
						return;
					}
					courseId = Integer.parseInt(dragString);
					if (sectionId == -1) return;
				}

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

				GridPane grid = (GridPane) cell.getParent();
				int startRow = GridPane.getRowIndex(cell);
				int col = GridPane.getColumnIndex(cell);
				int rowSpan = duration / INTERVAL_MINUTES;

				List<Pane> cellsToHighlight = getCells(
					grid,
					col,
					startRow,
					rowSpan
				);

				for (Pane p : cellsToHighlight) {
					p.getStyleClass().removeAll("drag-valid", "drag-conflict");
					if (result == ValidationResult.SUCCESS) {
						p.getStyleClass().add("drag-valid");
					} else {
						p.getStyleClass().add("drag-conflict");
					}
				}

				if (result == ValidationResult.SUCCESS) {
					if (activeDragTooltip != null) {
						activeDragTooltip.hide();
					}
				} else {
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
			if (event.getDragboard().hasString()) {
				String dragString = event.getDragboard().getString();
				int duration = 60;
				if (dragString.startsWith("MOVE:")) {
					String[] parts = dragString.split(":");
					if (parts.length > 4) duration = Integer.parseInt(parts[4]);
				}

				GridPane grid = (GridPane) cell.getParent();
				Integer startRow = GridPane.getRowIndex(cell);
				Integer col = GridPane.getColumnIndex(cell);

				if (startRow != null && col != null) {
					int rowSpan = duration / INTERVAL_MINUTES;
					List<Pane> cellsToClear = getCells(
						grid,
						col,
						startRow,
						rowSpan
					);
					for (Pane p : cellsToClear) {
						p
							.getStyleClass()
							.removeAll("drag-valid", "drag-conflict");
					}
				}
			} else {
				cell.getStyleClass().removeAll("drag-valid", "drag-conflict");
			}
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
				int duration = 60;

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
					if (parts.length > 4) {
						duration = Integer.parseInt(parts[4]);
					}
					isMove = true;
				} else {
					courseId = Integer.parseInt(dragString);
				}

				if (sectionId == -1) {
					// Should not happen if dragOver prevented it, but just in case
					return;
				}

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
			clearScheduleBlocks(gridSaturday);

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
			case 6:
				return gridSaturday;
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

		if (rowSpan < 1) {
			System.err.println(
				"Warning: Invalid schedule duration for schedule ID " +
				schedule.getId() +
				". Duration: " +
				durationMinutes +
				" minutes."
			);
			return;
		}

		VBox block = new VBox();
		block.getStyleClass().add("schedule-block");

		// Determine colors
		String sectionColor = schedule.getSection() != null
			? schedule.getSection().getColor()
			: null;
		String courseColor = schedule.getCourse() != null
			? schedule.getCourse().getColor()
			: null;
		String fillColor = sectionColor != null && !sectionColor.isEmpty()
			? sectionColor
			: courseColor;
		String strokeColor = sectionColor != null && !sectionColor.isEmpty()
			? sectionColor
			: courseColor;

		StringBuilder style = new StringBuilder();
		if (fillColor != null && !fillColor.isEmpty()) {
			style.append("-fx-background-color: ").append(fillColor).append(";");
		}
		if (strokeColor != null && !strokeColor.isEmpty()) {
			style
				.append(" -fx-border-color: ")
				.append(strokeColor)
				.append("; -fx-border-width: 2;");
		}
		if (style.length() > 0) {
			block.setStyle(style.toString());
		}

		boolean useLightText = shouldUseLightText(fillColor);
		String textColor = useLightText ? "#FDFDFD" : "#1A1A1A";

		Label nameLabel = new Label(schedule.getCourse().getName());
		nameLabel.setWrapText(true);
		nameLabel.getStyleClass().add("schedule-block-title");
		applyTextColor(nameLabel, textColor);
		block.getChildren().add(nameLabel);

		// Add Section Name
		if (schedule.getSection() != null) {
			Label sectionLabel = new Label(schedule.getSection().getName());
			sectionLabel.getStyleClass().add("schedule-block-subtitle");
			applyTextColor(sectionLabel, textColor);
			block.getChildren().add(sectionLabel);
		}

		Label timeLabel = new Label(
			formatTime(schedule.getStartTime()) +
			" - " +
			formatTime(schedule.getEndTime())
		);
		timeLabel.getStyleClass().add("schedule-block-time");
		applyTextColor(timeLabel, textColor);
		block.getChildren().add(timeLabel);

		// Optional meta row: instructor hint only (room is clear from column)
		HBox metaRow = new HBox(6);
		metaRow.getStyleClass().add("schedule-block-meta-row");
		String instructorName = schedule.getInstructor() != null
			? schedule.getInstructor().getDisplayName()
			: "Unknown";
		Label instructorChip = new Label("👤 " + instructorName);
		instructorChip.getStyleClass().add("schedule-block-chip");
		String chipBackground = useLightText
			? "rgba(255,255,255,0.25)"
			: "rgba(0,0,0,0.12)";
		instructorChip.setStyle(
			"-fx-background-color: " +
			chipBackground +
			"; -fx-text-fill: " +
			textColor +
			";"
		);
		metaRow.getChildren().add(instructorChip);
		block.getChildren().add(metaRow);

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
			if (
				!SessionManager.getInstance()
					.hasPermission(Permissions.SCHEDULE_EDIT)
			) {
				return;
			}
			// Only start drag if not resizing (check source or area)
			if (event.getY() > block.getHeight() - 10) return; // Bottom 10px for resize

			Dragboard db = block.startDragAndDrop(TransferMode.MOVE);
			ClipboardContent content = new ClipboardContent();
			int duration = schedule.getEndTime() - schedule.getStartTime();
			// Format: MOVE:scheduleId:courseId:sectionId:duration
			content.putString(
				"MOVE:" +
				schedule.getId() +
				":" +
				schedule.getCourse().getId() +
				":" +
				schedule.getSectionId() +
				":" +
				duration
			);
			db.setContent(content);
			event.consume();
		});

		block.setOnDragDone(event -> {
			if (event.getTransferMode() == TransferMode.MOVE) {}
			event.consume();
		});

		// Double-click to navigate to Course view
		block.setOnMouseClicked(event -> {
			if (event.getClickCount() == 2 && event.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
				MainController mainController = MainController.getInstance();
				if (mainController != null && schedule.getCourse() != null) {
					mainController.navigateToCourse(schedule.getCourse().getId());
				}
				event.consume();
			}
		});

		// Add delete button
		ContextMenu contextMenu = new ContextMenu();
		MenuItem copyItem = new MenuItem("Copy");
		copyItem.setOnAction(e -> {
			int duration = schedule.getEndTime() - schedule.getStartTime();
			clipboard = new ClipboardItem(
				schedule.getCourseId(),
				schedule.getSectionId(),
				duration
			);
		});

		MenuItem cutItem = new MenuItem("Cut");
		cutItem.setOnAction(e -> {
			int duration = schedule.getEndTime() - schedule.getStartTime();
			clipboard = new ClipboardItem(
				schedule.getCourseId(),
				schedule.getSectionId(),
				duration
			);
			try {
				scheduleService.deleteSchedule(schedule.getId());
				refreshSchedules();
			} catch (SQLException ex) {
				ex.printStackTrace();
			}
		});

		MenuItem deleteItem = new MenuItem("Delete");
		deleteItem.setOnAction(e -> {
			try {
				scheduleService.deleteSchedule(schedule.getId());
				refreshSchedules();
			} catch (SQLException ex) {
				ex.printStackTrace();
			}
		});
		contextMenu.getItems().addAll(copyItem, cutItem, deleteItem);
		block.setOnContextMenuRequested(e -> {
			boolean canDelete = SessionManager.getInstance()
				.hasPermission(Permissions.SCHEDULE_DELETE);
			cutItem.setVisible(canDelete);
			deleteItem.setVisible(canDelete);
			contextMenu.show(block, e.getScreenX(), e.getScreenY());
		});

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

		if (
			SessionManager.getInstance()
				.hasPermission(Permissions.SCHEDULE_EDIT)
		) {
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
		} else {
			resizeHandle.setVisible(false);
			resizeHandle.setCursor(javafx.scene.Cursor.DEFAULT);
		}

		grid.add(block, colIndex, startRow, 1, rowSpan);
	}

	private String formatTime(int minutes) {
		int h = minutes / 60;
		int m = minutes % 60;
		return String.format("%02d:%02d", h, m);
	}

	private boolean shouldUseLightText(String hexColor) {
		if (hexColor == null || hexColor.isBlank()) {
			return false;
		}
		try {
			Color fxColor = Color.web(hexColor);
			double luminance = relativeLuminance(fxColor);
			double saturation = fxColor.getSaturation();
			if (luminance < 0.45) {
				return true;
			}
			if (luminance > 0.75) {
				return false;
			}
			return saturation > 0.6 && luminance < 0.6;
		} catch (IllegalArgumentException ex) {
			return false;
		}
	}

	private double relativeLuminance(Color color) {
		double r = linearizeChannel(color.getRed());
		double g = linearizeChannel(color.getGreen());
		double b = linearizeChannel(color.getBlue());
		return 0.2126 * r + 0.7152 * g + 0.0722 * b;
	}

	private double linearizeChannel(double value) {
		return value <= 0.03928
			? value / 12.92
			: Math.pow((value + 0.055) / 1.055, 2.4);
	}

	private void applyTextColor(Labeled labeled, String hexColor) {
		if (labeled == null || hexColor == null) {
			return;
		}
		String existing = labeled.getStyle();
		String style = "-fx-text-fill: " + hexColor + ";";
		if (existing != null && !existing.isBlank()) {
			style = existing + " " + style;
		}
		labeled.setStyle(style);
	}
}
