package scheduler.app;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;

/**
 * Opens the hosted web version of Jikan in the default browser.
 * Run this class instead of {@link App} to go straight to the website.
 *
 * Set SITE_URL below once the Vercel deployment is live. You can also
 * override it without editing code via the SCHEDULER_WEB_URL env variable.
 * While SITE_URL is still the placeholder, the local copy in /web is opened.
 */
public class WebLauncher {

	private static final String SITE_URL = "https://studentdirectory-web.vercel.app";

	public static void main(String[] args) throws Exception {
		String url = System.getenv("SCHEDULER_WEB_URL");
		if (url == null || url.isBlank()) url = SITE_URL;

		URI target;
		if (url.contains("REPLACE-ME")) {
			File local = new File("web/index.html").getAbsoluteFile();
			target = local.toURI();
			System.out.println("SITE_URL not set yet, opening local copy: " + target);
		} else {
			target = URI.create(url);
			System.out.println("Opening " + target);
		}

		if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
			Desktop.getDesktop().browse(target);
		} else {
			System.out.println("Could not open a browser automatically. Visit: " + target);
		}
	}
}
