package scheduler.util;

import java.io.File;
import javafx.stage.FileChooser;
import javafx.stage.Window;

public class FileDialogUtils {

    public static void configureFileChooser(FileChooser fileChooser, String title) {
        fileChooser.setTitle(title);
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter(DataFormat.JSON.getDescription(), DataFormat.JSON.getExtension()),
            new FileChooser.ExtensionFilter(DataFormat.CSV.getDescription(), DataFormat.CSV.getExtension()),
            new FileChooser.ExtensionFilter(DataFormat.EXCEL.getDescription(), DataFormat.EXCEL.getExtension())
        );
    }

    public static File showOpenDialog(Window owner, String title) {
        FileChooser fileChooser = new FileChooser();
        configureFileChooser(fileChooser, title);
        return fileChooser.showOpenDialog(owner);
    }

    public static File showSaveDialog(Window owner, String title, String initialFileName) {
        FileChooser fileChooser = new FileChooser();
        configureFileChooser(fileChooser, title);
        fileChooser.setInitialFileName(initialFileName);
        return fileChooser.showSaveDialog(owner);
    }
}
