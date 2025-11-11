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

		for (String author : getAuthors()) {
			System.out.println(" - " + author);
		}

		System.out.println();
		System.out.println("-----------------------------------------------");
		System.out.println();
	}

	public static final String[] getAuthors() {
		class Author {
			String name, firstName, middle, lastName;

			Author(String firstName, String middle, String lastName) {
				this.firstName = firstName;
				this.middle = middle;
				this.lastName = lastName;
				this.name = firstName + " " + middle.charAt(0) + ". " + lastName;
			}

			enum STRING_FORMAT_TYPE {
				FIRST_MIDDLE_LAST,
				FIRST_LAST,
				FIRST_MIDDLE_INITIAL_LAST,
				LAST_COMMA_FIRST_MIDDLE,
			}
			public String toStr() {
				return toStr(STRING_FORMAT_TYPE.FIRST_MIDDLE_LAST);
			}
			public String toStr(STRING_FORMAT_TYPE formatType) {
				switch (formatType) {
					case FIRST_MIDDLE_LAST:
						return firstName + " " + middle + " " + lastName;
					case FIRST_LAST:
						return firstName + " " + lastName;
					case FIRST_MIDDLE_INITIAL_LAST:
						return firstName + " " + middle.charAt(0) + ". " + lastName;
					case LAST_COMMA_FIRST_MIDDLE:
						return lastName + ", " + firstName + " " + middle;
					default:
						return name;
				}
			}
		}

		return new String[] {
			new Author("Rhammzthienne", "Rurac", "Tindoy").toStr(),
			new Author("Raisen", "Versoza", "Cadavez").toStr(),
			new Author("Jerald", "Arbuso", "Dasillo").toStr(),
		};
	}
}
