package scheduler.util;

import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonType;

/** Utility helpers for common dialog interactions. */
public final class DialogUtils {

	private DialogUtils() {}

	public static boolean confirmBulkDelete(String entityLabel, int count) {
		Alert alert = new Alert(AlertType.CONFIRMATION);
		alert.setTitle("Confirm Delete");
		alert.setHeaderText(null);
		String noun = count == 1 ? entityLabel : entityLabel + "s";
		alert.setContentText(
			String.format(
				"Delete %d selected %s? This action cannot be undone.",
				count,
				noun
			)
		);
		Optional<ButtonType> response = alert.showAndWait();
		return response.isPresent() && response.get() == ButtonType.OK;
	}

	public static void showInfo(String title, String content) {
		Alert alert = new Alert(AlertType.INFORMATION);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}

	public static void showError(String title, String content) {
		Alert alert = new Alert(AlertType.ERROR);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}
}
