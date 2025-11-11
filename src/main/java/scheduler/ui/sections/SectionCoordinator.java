package scheduler.ui.sections;

/**
 * Callbacks exposed back to the hosting {@code SchedulerMainView} so sections can
 * update shared UI state or trigger cross-section refreshes.
 */
public interface SectionCoordinator {
	void setStatus(String message);

	void showError(String title, String message);

	void onBookingsChanged();

	void onRoomsChanged();

	void onUsersChanged();

	void onNotificationsChanged();
}
