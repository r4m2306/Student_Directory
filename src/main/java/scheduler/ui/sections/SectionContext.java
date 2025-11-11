package scheduler.ui.sections;

import java.util.Objects;
import javafx.stage.Stage;
import scheduler.service.SchedulerSystem;
import scheduler.user.User;

/**
 * Bundles shared runtime dependencies required by section controllers.
 */
public final class SectionContext {

	private final SchedulerSystem schedulerSystem;
	private final Stage primaryStage;
	private final User currentUser;
	private final SectionCoordinator coordinator;

	public SectionContext(
		SchedulerSystem schedulerSystem,
		Stage primaryStage,
		User currentUser,
		SectionCoordinator coordinator
	) {
		this.schedulerSystem = Objects.requireNonNull(schedulerSystem);
		this.primaryStage = Objects.requireNonNull(primaryStage);
		this.currentUser = Objects.requireNonNull(currentUser);
		this.coordinator = Objects.requireNonNull(coordinator);
	}

	public SchedulerSystem schedulerSystem() {
		return schedulerSystem;
	}

	public Stage primaryStage() {
		return primaryStage;
	}

	public User currentUser() {
		return currentUser;
	}

	public SectionCoordinator coordinator() {
		return coordinator;
	}

	public void setStatus(String message) {
		coordinator.setStatus(message);
	}

	public void showError(String title, String message) {
		coordinator.showError(title, message);
	}
}
