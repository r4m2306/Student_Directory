package scheduler.ui.sections;

import javafx.scene.Parent;

/**
 * Minimal contract for lazily-constructed sections hosted inside the main view.
 */
public interface MainViewSection {
	Parent getView();

	/**
	 * Invoked whenever the section becomes the active view.
	 */
	default void onShow() {}
}
