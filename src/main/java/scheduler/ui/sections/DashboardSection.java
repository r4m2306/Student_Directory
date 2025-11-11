package scheduler.ui.sections;

import static scheduler.ui.ViewFormatters.DISPLAY_DATE_FORMAT;
import static scheduler.ui.ViewFormatters.formatDurationMinutes;
import static scheduler.ui.ViewFormatters.formatPercentage;
import static scheduler.ui.ViewFormatters.scheduleDisplayName;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.Parent;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import scheduler.model.Schedule;
import scheduler.service.DashboardMetrics;
import scheduler.ui.UIStyles;

/**
 * Encapsulates the overview dashboard tiles and charts.
 */
public final class DashboardSection implements MainViewSection {

	private final SectionContext context;

	private ScrollPane root;
	private Label rangeLabel;
	private Label upcomingCountLabel;
	private Label pendingCountLabel;
	private Label utilizationLabel;
	private Label userCountLabel;
	private Label roomCountLabel;
	private Label todayBookingsLabel;
	private Label todayCreatedLabel;
	private Label capacityLabel;
	private Label utilizationDetailLabel;
	private Label upcomingPlaceholder;
	private Label pendingPlaceholder;
	private PieChart utilizationPieChart;
	private PieChart.Data bookedSlice;
	private PieChart.Data idleSlice;

	private final ObservableList<Schedule> upcomingItems =
		FXCollections.observableArrayList();
	private final ObservableList<
		DashboardMetrics.PendingApproval
	> pendingItems = FXCollections.observableArrayList();

	public DashboardSection(SectionContext context) {
		this.context = context;
	}

	@Override
	public Parent getView() {
		if (root == null) {
			root = buildView();
			refreshMetrics();
		}
		return root;
	}

	@Override
	public void onShow() {
		refreshMetrics();
	}

	public void refreshMetrics() {
		if (rangeLabel == null) {
			return;
		}
		DashboardMetrics metrics = context
			.schedulerSystem()
			.getDashboardMetrics(context.currentUser());
		rangeLabel.setText(
			"Window: " +
			metrics.rangeStart().format(DISPLAY_DATE_FORMAT) +
			" -> " +
			metrics.rangeEnd().format(DISPLAY_DATE_FORMAT)
		);
		upcomingCountLabel.setText(Integer.toString(metrics.upcomingCount()));
		pendingCountLabel.setText(Integer.toString(metrics.pendingCount()));
		utilizationLabel.setText(
			formatPercentage(metrics.averageUtilization())
		);
		upcomingItems.setAll(metrics.upcomingSchedules());
		pendingItems.setAll(metrics.pendingApprovals());

		long bookedMinutes = metrics.occupiedMinutes();
		long idleMinutes = metrics.idleMinutes();
		long totalMinutes = bookedMinutes + idleMinutes;

		if (userCountLabel != null) {
			userCountLabel.setText(Integer.toString(metrics.totalUsers()));
		}
		if (roomCountLabel != null) {
			roomCountLabel.setText(Integer.toString(metrics.totalRooms()));
		}
		if (todayBookingsLabel != null) {
			todayBookingsLabel.setText(
				Integer.toString(metrics.schedulesToday())
			);
		}
		if (todayCreatedLabel != null) {
			todayCreatedLabel.setText(
				Integer.toString(metrics.schedulesCreatedToday())
			);
		}
		if (capacityLabel != null) {
			capacityLabel.setText(
				metrics.currentCapacity() + " / " + metrics.maxCapacity()
			);
		}
		if (utilizationDetailLabel != null) {
			String detail = totalMinutes <= 0
				? "No utilization data for this window."
				: "Booked " +
				formatDurationMinutes(bookedMinutes) +
				" - Idle " +
				formatDurationMinutes(idleMinutes);
			utilizationDetailLabel.setText(detail);
		}
		if (bookedSlice != null) {
			bookedSlice.setPieValue(Math.max(bookedMinutes, 0L));
		}
		if (idleSlice != null) {
			idleSlice.setPieValue(Math.max(idleMinutes, 0L));
		}
		applyPieChartMonochromeStyle(utilizationPieChart);

		if (upcomingPlaceholder != null) {
			upcomingPlaceholder.setText(
				upcomingItems.isEmpty()
					? "No upcoming schedules in the next 7 days."
					: ""
			);
		}
		if (pendingPlaceholder != null) {
			pendingPlaceholder.setText(
				pendingItems.isEmpty() ? "No pending approvals right now." : ""
			);
		}
	}

	private ScrollPane buildView() {
		VBox layout = new VBox(24);
		layout.setPadding(new Insets(18, 18, 24, 18));
		layout.setStyle("-fx-background-color: transparent;");

		rangeLabel = new Label("Overview");
		rangeLabel.setStyle(
			"-fx-text-fill: #111111; -fx-font-size: 14px; -fx-font-weight: bold;"
		);
		layout.getChildren().add(rangeLabel);

		upcomingCountLabel = createMetricValueLabel();
		pendingCountLabel = createMetricValueLabel();
		utilizationLabel = createMetricValueLabel();
		userCountLabel = createMetricValueLabel();
		roomCountLabel = createMetricValueLabel();
		todayBookingsLabel = createMetricValueLabel();
		todayCreatedLabel = createMetricValueLabel();
		capacityLabel = createMetricValueLabel();

		FlowPane statRow = new FlowPane();
		statRow.setHgap(16);
		statRow.setVgap(16);
		statRow.setPrefWrapLength(960);
		statRow.setRowValignment(VPos.TOP);
		statRow
			.getChildren()
			.addAll(
				createStatCard(
					"Upcoming schedules",
					upcomingCountLabel,
					"Next 7 days"
				),
				createStatCard(
					"Pending approvals",
					pendingCountLabel,
					"Invites awaiting action"
				),
				createStatCard(
					"Utilization",
					utilizationLabel,
					"Average (7-day window)"
				)
			);

		switch (context.currentUser().getRole()) {
			case ADMIN -> {
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Total users",
							userCountLabel,
							"Active accounts"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Total rooms",
							roomCountLabel,
							"Rooms managed"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Schedules today",
							todayBookingsLabel,
							"Schedules happening today"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Capacity in use",
							capacityLabel,
							"Current vs total capacity"
						)
					);
			}
			case SCHEDULER -> {
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Total rooms",
							roomCountLabel,
							"Rooms managed"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Schedules today",
							todayBookingsLabel,
							"Schedules happening today"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Schedules created today",
							todayCreatedLabel,
							"New schedules logged"
						)
					);
				statRow
					.getChildren()
					.add(
						createStatCard(
							"Capacity in use",
							capacityLabel,
							"Current vs total capacity"
						)
					);
			}
			case MEMBER, GUEST -> {
				// Base cards only.
			}
		}
		layout.getChildren().add(statRow);

		HBox contentRow = new HBox(16);
		contentRow.setAlignment(javafx.geometry.Pos.TOP_LEFT);

		VBox upcomingCard = createContentCard("Upcoming schedule");
		upcomingPlaceholder = createDashboardPlaceholder(
			"No upcoming schedules in the next 7 days."
		);
		ListView<Schedule> upcomingList = new ListView<>(upcomingItems);
		upcomingList.setPlaceholder(upcomingPlaceholder);
		configureDashboardListView(upcomingList);
		upcomingList.setCellFactory(list ->
			new ListCell<>() {
				@Override
				protected void updateItem(Schedule item, boolean empty) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						return;
					}
					StringBuilder builder = new StringBuilder();
					builder.append(scheduleDisplayName(item));
					builder.append(System.lineSeparator());
					builder
						.append(item.getRoom().getName())
						.append(" - Owner: ")
						.append(item.getBookedBy());
					setText(builder.toString());
					setGraphic(null);
					setStyle(
						"-fx-text-fill: #111111; -fx-padding: 6 0 6 0; -fx-background-color: transparent;"
					);
				}
			}
		);
		VBox.setVgrow(upcomingList, Priority.ALWAYS);
		upcomingCard.getChildren().add(upcomingList);
		HBox.setHgrow(upcomingCard, Priority.ALWAYS);

		VBox pendingCard = createContentCard("Pending approvals");
		pendingPlaceholder = createDashboardPlaceholder(
			"No pending approvals right now."
		);
		ListView<DashboardMetrics.PendingApproval> pendingList = new ListView<>(
			pendingItems
		);
		pendingList.setPlaceholder(pendingPlaceholder);
		configureDashboardListView(pendingList);
		pendingList.setCellFactory(list ->
			new ListCell<>() {
				@Override
				protected void updateItem(
					DashboardMetrics.PendingApproval item,
					boolean empty
				) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						return;
					}
					setText(describePending(item));
					setGraphic(null);
					setStyle(
						"-fx-text-fill: #111111; -fx-padding: 6 0 6 0; -fx-background-color: transparent;"
					);
				}
			}
		);
		VBox.setVgrow(pendingList, Priority.ALWAYS);
		pendingCard.getChildren().add(pendingList);
		HBox.setHgrow(pendingCard, Priority.ALWAYS);

		VBox chartCard = createContentCard("Utilization mix");
		utilizationPieChart = new PieChart();
		bookedSlice = new PieChart.Data("Booked", 0);
		idleSlice = new PieChart.Data("Idle", 0);
		utilizationPieChart.getData().setAll(bookedSlice, idleSlice);
		utilizationPieChart.setLegendVisible(false);
		utilizationPieChart.setLabelsVisible(false);
		utilizationPieChart.setClockwise(true);
		utilizationPieChart.setStartAngle(90);
		utilizationPieChart.setStyle("-fx-background-color: transparent;");
		utilizationPieChart.setMinHeight(220);
		VBox.setVgrow(utilizationPieChart, Priority.ALWAYS);
		utilizationDetailLabel = new Label(
			"No utilization data for this window."
		);
		utilizationDetailLabel.setStyle(
			"-fx-text-fill: #444444; -fx-font-size: 12px;"
		);
		chartCard
			.getChildren()
			.addAll(utilizationPieChart, utilizationDetailLabel);
		HBox.setHgrow(chartCard, Priority.SOMETIMES);

		contentRow.getChildren().addAll(upcomingCard, pendingCard, chartCard);
		layout.getChildren().add(contentRow);

		ScrollPane scroller = UIStyles.wrapInScroll(layout);
		applyPieChartMonochromeStyle(utilizationPieChart);
		return scroller;
	}

	private Label createMetricValueLabel() {
		Label value = new Label("--");
		value.setStyle(
			"-fx-text-fill: #000000; -fx-font-size: 32px; -fx-font-weight: bold;"
		);
		return value;
	}

	private VBox createStatCard(
		String title,
		Label valueLabel,
		String subtitle
	) {
		Label heading = new Label(title);
		heading.setStyle(
			"-fx-text-fill: #111111; -fx-font-size: 12px; -fx-font-weight: bold;"
		);
		Label caption = new Label(subtitle);
		caption.setStyle(UIStyles.CARD_CAPTION_STYLE);
		VBox card = new VBox(8, heading, valueLabel, caption);
		card.setPadding(UIStyles.CARD_PADDING);
		card.setStyle(UIStyles.CARD_STYLE);
		card.setMinWidth(220);
		return card;
	}

	private VBox createContentCard(String title) {
		return UIStyles.createCard(title);
	}

	private Label createDashboardPlaceholder(String message) {
		Label placeholder = new Label(message);
		placeholder.setStyle("-fx-text-fill: #666666; -fx-font-size: 12px;");
		placeholder.setWrapText(true);
		return placeholder;
	}

	private void configureDashboardListView(ListView<?> list) {
		list.setPrefHeight(260);
		list.setFocusTraversable(false);
		list.setStyle(
			"-fx-background-color: transparent;" +
			"-fx-control-inner-background: #ffffff;" +
			"-fx-border-color: transparent;" +
			"-fx-selection-bar: #111111;" +
			"-fx-selection-bar-text: #ffffff;"
		);
	}

	private void applyPieChartMonochromeStyle(PieChart chart) {
		if (chart == null) {
			return;
		}
		Platform.runLater(() -> {
			String[] palette = { "#111111", "#666666", "#b0b0b0", "#dedede" };
			int index = 0;
			for (PieChart.Data slice : chart.getData()) {
				if (slice.getNode() != null) {
					String color = palette[index % palette.length];
					slice.getNode().setStyle("-fx-pie-color: " + color + ";");
				}
				index++;
			}
		});
	}

	private String describePending(DashboardMetrics.PendingApproval entry) {
		StringBuilder builder = new StringBuilder();
		if (entry.awaitingUserResponse()) {
			builder.append("Awaiting your response");
		} else {
			builder
				.append(entry.pendingCount())
				.append(" pending ")
				.append(entry.pendingCount() == 1 ? "approval" : "approvals");
		}
		builder.append(System.lineSeparator());
		builder.append(scheduleDisplayName(entry.schedule()));
		String owner = entry.schedule().getBookedBy();
		if (
			entry.awaitingUserResponse() &&
			owner.equalsIgnoreCase(context.currentUser().getUsername())
		) {
			return builder.toString();
		}
		builder.append(System.lineSeparator());
		builder.append(
			entry.awaitingUserResponse() ? "Organized by " : "Owner: "
		);
		builder.append(owner);
		return builder.toString();
	}
}
