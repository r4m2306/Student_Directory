package scheduler.util;

import java.io.File;

public enum DataFormat {
    JSON("JSON Files", "*.json"),
    CSV("CSV Files", "*.csv"),
    EXCEL("Excel Files", "*.xlsx");

    private final String description;
    private final String extension;

    DataFormat(String description, String extension) {
        this.description = description;
        this.extension = extension;
    }

    public String getDescription() {
        return description;
    }

    public String getExtension() {
        return extension;
    }

    public static DataFormat fromFile(File file) {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".json")) return JSON;
        if (name.endsWith(".csv")) return CSV;
        if (name.endsWith(".xlsx")) return EXCEL;
        return JSON; // Default
    }
}
