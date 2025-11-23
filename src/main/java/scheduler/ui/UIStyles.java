package scheduler.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Centralized styling and color helpers. Use the helper methods to keep
 * button colors and hover behaviour consistent and easy to change.
 */

/**
 * Shared UI styling helpers for Scheduler views.
 */
public final class UIStyles {
	// Color palette
	public static final String COLOR_WHITE = "#ffffff";
	public static final String COLOR_OVERNIGHT = "#0f172a";
	public static final String COLOR_NAVY = "#1d2a4b";
	public static final String COLOR_INDIGO = "#5c6ef7";
	public static final String COLOR_SKY = "#34c6ff";
	public static final String COLOR_LILAC = "#c7d2fe";
	public static final String COLOR_ROSE = "#ff7eb6";
	public static final String COLOR_MUTED = "#4f566b";
	public static final String COLOR_SMOKE = "rgba(15, 23, 42, 0.08)";

	// App-level semantic colors
	public static final String COLOR_BG = "#f5f7ff";
	public static final String COLOR_CARD_BG = COLOR_WHITE;
	public static final String COLOR_CARD_BORDER = COLOR_SMOKE;
	public static final String COLOR_PRIMARY = COLOR_INDIGO;
	public static final String COLOR_PRIMARY_HOVER = "#454bd6";
	public static final String COLOR_ON_PRIMARY = COLOR_WHITE;
	public static final String COLOR_SECONDARY = "#eef2ff";
	public static final String COLOR_SECONDARY_HOVER = "#e0e7ff";
	public static final String COLOR_ACCENT = COLOR_SKY;
	public static final String COLOR_DANGER = COLOR_ROSE;
	public static final String COLOR_TEXT = "#0f172a";

	public static final String APP_BACKGROUND_STYLE =
		"-fx-background-color: linear-gradient(to bottom right, #f4f6ff, #e3ebff);";
	public static final String CARD_STYLE =
		"-fx-background-color: " + COLOR_CARD_BG + ";" +
		"-fx-border-color: " + COLOR_CARD_BORDER + ";" +
		"-fx-border-width: 1;" +
		"-fx-background-radius: 16px;" +
		"-fx-border-radius: 16px;" +
		"-fx-effect: dropshadow(gaussian, rgba(15,23,42,0.12), 22, 0.0, 0, 8);";
	public static final String CARD_ALT_STYLE =
		"-fx-background-color: linear-gradient(from 0% 100% to 100% 0%, " + COLOR_INDIGO + " 0%, " + COLOR_SKY + " 100%);" +
		"-fx-background-radius: 20px;" +
		"-fx-border-radius: 20px;" +
		"-fx-effect: dropshadow(gaussian, rgba(92,110,247,0.35), 28, 0.0, 0, 10);";
	public static final String CARD_HEADER_STYLE =
		"-fx-text-fill: " + COLOR_NAVY + "; -fx-font-size: 14px; -fx-font-weight: bold;";
	public static final String CARD_CAPTION_STYLE =
		"-fx-text-fill: " + COLOR_MUTED + "; -fx-font-size: 12px;";
	public static final Insets CARD_PADDING = new Insets(18);

	// Button templates
	private static final String BUTTON_BASE_TEMPLATE =
		"-fx-font-size: 14px; -fx-padding: 12 22; -fx-font-weight: bold; -fx-background-radius: 12px; -fx-border-radius: 12px;";

	/** Apply a primary (filled) style and hover behaviour to a button. */
	public static void stylePrimaryButton(Button b) {
		String base = "-fx-background-color: linear-gradient(from 0% 100% to 100% 0%, " + COLOR_INDIGO + " 0%, " + COLOR_SKY + " 100%); -fx-text-fill: " + COLOR_ON_PRIMARY + "; " + BUTTON_BASE_TEMPLATE;
		String hover = "-fx-background-color: linear-gradient(from 0% 100% to 100% 0%, #454bd6 0%, #2cb0ff 100%); -fx-text-fill: " + COLOR_ON_PRIMARY + "; " + BUTTON_BASE_TEMPLATE;
		applyHoverStyles(b, base, hover);
	}

	/** Apply a secondary (outlined/neutral) style and hover behaviour. */
	public static void styleSecondaryButton(Button b) {
		String base = "-fx-background-color: transparent; -fx-border-color: transparent; -fx-text-fill: " + COLOR_PRIMARY + "; -fx-background-radius: 12px; -fx-border-radius: 12px; " + BUTTON_BASE_TEMPLATE;
		String hover = "-fx-background-color: rgba(92,110,247,0.12); -fx-border-color: transparent; -fx-text-fill: " + COLOR_PRIMARY + "; -fx-background-radius: 12px; -fx-border-radius: 12px; " + BUTTON_BASE_TEMPLATE;
		applyHoverStyles(b, base, hover);
	}

	/** Apply a ghost/transparent button style. */
	public static void styleGhostButton(Button b) {
		String base = "-fx-background-color: transparent; -fx-text-fill: " + COLOR_PRIMARY + "; -fx-background-radius: 8px; -fx-border-radius: 8px; " + BUTTON_BASE_TEMPLATE;
		String hover = "-fx-background-color: rgba(0,0,0,0.04); -fx-text-fill: " + COLOR_PRIMARY + "; -fx-background-radius: 8px; -fx-border-radius: 8px; " + BUTTON_BASE_TEMPLATE;
		applyHoverStyles(b, base, hover);
	}

	// Style for the left intro card (gradient background)
	public static final String LEFT_INTRO_STYLE =
		"-fx-background-color: linear-gradient(from 0% 0% to 100% 100%, " + COLOR_PRIMARY + " 0%, " + COLOR_ACCENT + " 100%);" +
		"-fx-text-fill: " + COLOR_ON_PRIMARY + "; -fx-background-radius: 12px; -fx-border-radius: 12px; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 14, 0.0, 0, 6);";

	/** Nav button styling with active state and hover behaviour. */
	public static void styleNavButton(Button b, boolean active) {
		String base = "-fx-background-color: transparent; -fx-text-fill: " + COLOR_ON_PRIMARY + "; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 12 16; -fx-border-color: transparent; -fx-background-radius: 0; -fx-border-radius: 0;";
		String activeStyle = "-fx-background-color: " + COLOR_PRIMARY_HOVER + "; -fx-text-fill: " + COLOR_ON_PRIMARY + "; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 12 16; -fx-border-color: transparent; -fx-background-radius: 0; -fx-border-radius: 0;";
		String hover = "-fx-background-color: rgba(255,255,255,0.04); -fx-text-fill: " + COLOR_ON_PRIMARY + "; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 12 16; -fx-border-color: transparent; -fx-background-radius: 0; -fx-border-radius: 0;";
		if (active) {
			applyHoverStyles(b, activeStyle, activeStyle);
		} else {
			applyHoverStyles(b, base, hover);
		}
	}

	public static void setNavButtonActive(Button b, boolean active) {
		styleNavButton(b, active);
	}

	private static void applyHoverStyles(Button b, String baseStyle, String hoverStyle) {
		b.setStyle(baseStyle);
		b.setOnMouseEntered(e -> b.setStyle(hoverStyle));
		b.setOnMouseExited(e -> b.setStyle(baseStyle));
	}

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
