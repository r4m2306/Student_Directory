package scheduler.util;

import java.net.URL;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import org.girod.javafx.svgimage.SVGImage;
import org.girod.javafx.svgimage.SVGLoader;

public class IconUtils {

	private static final double ICON_SIZE = 32.0;

	public static void setButtonIcon(
		Button button,
		String iconName,
		String labelText
	) {
		String path = "/images/icons/" + iconName + ".svg";
		URL url = IconUtils.class.getResource(path);

		Node iconNode = null;
		if (url != null) {
			try {
				SVGImage svgImage = SVGLoader.load(url, ICON_SIZE);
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
}
