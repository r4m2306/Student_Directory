package scheduler.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Shared UI styling helpers for Scheduler views.
 */
public final class UIStyles {

	public static final String APP_BACKGROUND_STYLE =
		"-fx-background-color: #f5f5f5;";
	public static final String CARD_STYLE =
		"-fx-background-color: #ffffff;" +
		"-fx-border-color: #111111;" +
		"-fx-border-width: 1;" +
		"-fx-background-radius: 0;" +
		"-fx-border-radius: 0;" +
		"-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.14), 16, 0, 0, 6);";
	public static final String CARD_HEADER_STYLE =
		"-fx-text-fill: #111111; -fx-font-size: 14px; -fx-font-weight: bold;";
	public static final String CARD_CAPTION_STYLE =
		"-fx-text-fill: #666666; -fx-font-size: 12px;";
	public static final Insets CARD_PADDING = new Insets(18);

	private UIStyles() {
		// Utility class
	}

	public static VBox createCard(String title, Node... body) {
		Label heading = new Label(title);
		heading.setStyle(CARD_HEADER_STYLE);
		return createCardWithHeader(heading, body);
	}

	public static VBox createCardWithHeader(Node header, Node... body) {
		VBox container = new VBox(12);
		container.setPadding(CARD_PADDING);
		container.setStyle(CARD_STYLE);
		if (header != null) {
			container.getChildren().add(header);
		}
		if (body != null && body.length > 0) {
			container.getChildren().addAll(body);
		}
		return container;
	}

	public static VBox createPageContainer(Node... sections) {
		VBox container = new VBox(18);
		container.setPadding(new Insets(18));
		container.setStyle("-fx-background-color: transparent;");
		container.getChildren().addAll(sections);
		return container;
	}

	public static HBox createActionRow(Node... nodes) {
		HBox row = new HBox(8);
		row.getChildren().addAll(nodes);
		row.setAlignment(Pos.CENTER_LEFT);
		return row;
	}

	public static ScrollPane wrapInScroll(Node content) {
		ScrollPane scrollPane = new ScrollPane(content);
		scrollPane.setFitToWidth(true);
		scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
		scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
		scrollPane.setStyle(
			"-fx-background-color: transparent; -fx-background: transparent;"
		);
		return scrollPane;
	}
}
