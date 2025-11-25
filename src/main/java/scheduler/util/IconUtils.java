package scheduler.util;

import java.net.URL;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.girod.javafx.svgimage.SVGImage;
import org.girod.javafx.svgimage.SVGLoader;

public class IconUtils {

	private static final double SIDEBAR_ICON_SIZE = 20.0;
	private static final double TOOLBAR_ICON_SIZE = 32.0;

	public static void setToolbarIcon(
		Button button,
		String iconName,
		String labelText
	) {
		String path = "/images/icons/" + iconName + ".svg";
		URL url = IconUtils.class.getResource(path);

		Node iconNode = null;
		if (url != null) {
			try {
				SVGImage svgImage = SVGLoader.load(url, TOOLBAR_ICON_SIZE);
				iconNode = svgImage;
			} catch (Exception e) {
				System.err.println("Failed to load SVG: " + path);
				e.printStackTrace();
			}
		}

		if (iconNode == null) {
			iconNode = new javafx.scene.layout.Region();
		}

		button.setGraphic(iconNode);
		button.setText(labelText);
		button.setContentDisplay(ContentDisplay.TOP);
		button.setGraphicTextGap(14);
	}

	public static void setSidebarIcon(Button button, String iconName) {
		String path = "/images/icons/sidebar/" + iconName + ".svg";
		URL url = IconUtils.class.getResource(path);

		Node iconNode = null;
		if (url != null) {
			try {
				SVGImage svgImage = SVGLoader.load(url, SIDEBAR_ICON_SIZE);
				iconNode = svgImage;
			} catch (Exception e) {
				System.err.println("Failed to load SVG: " + path);
				e.printStackTrace();
			}
		}

		if (iconNode != null) {
			StackPane container = new StackPane(iconNode);
			container.setMinWidth(SIDEBAR_ICON_SIZE);
			container.setPrefWidth(SIDEBAR_ICON_SIZE);
			container.setMaxWidth(SIDEBAR_ICON_SIZE);
			container.setAlignment(Pos.CENTER);

			button.setGraphic(container);
			button.setContentDisplay(ContentDisplay.LEFT);
			button.setGraphicTextGap(20);
		}

		button.getStyleClass().add("sidebar-button");
	}

	public static Node getSidebarIconNode(String iconName) {
		String path = "/images/icons/sidebar/" + iconName + ".svg";
		URL url = IconUtils.class.getResource(path);

		if (url != null) {
			try {
				SVGImage svgImage = SVGLoader.load(url, SIDEBAR_ICON_SIZE);
				return svgImage;
			} catch (Exception e) {
				System.err.println("Failed to load SVG: " + path);
				e.printStackTrace();
			}
		}
		return null;
	}
}
