package scheduler;

import scheduler.util.Logger;

/**
 * Deprecated CLI entry point. Logs a notice and exits immediately.
 */
public final class Main {

	private static final Logger LOG = Logger.forClass(Main.class);

	private Main() {}

	public static void main(String[] args) {
		LOG.warn("The CLI entry point is deprecated. Launching the GUI via scheduler.ui.GuiLauncher instead.");

		// run GUI launcher
		scheduler.ui.GuiLauncher.main(args);
	}
}
