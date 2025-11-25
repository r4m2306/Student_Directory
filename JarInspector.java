import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class JarInspector {

	public static void main(String[] args) throws Exception {
		try (ZipFile zip = new ZipFile(args[0])) {
			Enumeration<? extends ZipEntry> entries = zip.entries();
			while (entries.hasMoreElements()) {
				System.out.println(entries.nextElement().getName());
			}
		}
	}
}
