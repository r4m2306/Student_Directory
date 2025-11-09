package scheduler;

import javafx.application.Application;
import scheduler.ui.SchedulerApp;

/**
 * Deprecated CLI entry point. Logs a notice and exits immediately.
 */
public final class Main {

	private Main() {}

	public static void main(String[] args) {
		startCliPrint();
		Application.launch(SchedulerApp.class, args);
	}

	private static void startCliPrint() {
		String[] cliLogo = {
				"",
				"",
				"   o8o  o8o  oooo",
				"   `^'  `^'  `888",
				"   oooo oooo   888  oooo   .oooo.   ooo. .oo.",
				"   `888 `888   888 .8P'   `P  )88b  `888P^Y88b",
				"    888  888   888888.     .oP^888   888   888",
				"    888  888   888 `88b.  d8(  888   888   888",
				"    888 o888o o888o o888o `Y888^^8o o888o o888o",
				"    888",
				".o. 88P",
				"`Y888P",
				"",
				"",
		};
		for (String line : cliLogo) {
			System.out.println(line);
		}

		System.out.println("presented by");

		String[] authors = {
				"Rhammzthienne R. Tindoy",
				"Raisen V. Cadavez",
				"Jerald A. Dasillo",
		};
		for (String author : authors) {
			System.out.println(" - " + author);
		}

		System.out.println();
		System.out.println("-----------------------------------------------");
		System.out.println();
	}
}
