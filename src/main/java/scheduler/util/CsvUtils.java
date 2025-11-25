package scheduler.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CsvUtils {

    public static String serialize(List<Map<String, Object>> data) {
        if (data == null || data.isEmpty()) {
            return "";
        }

        // Collect all unique keys (headers)
        List<String> headers = new ArrayList<>();
        // Use the first item to determine headers, assuming uniform structure
        // Or iterate all to find all possible keys if structure varies (but usually uniform for CSV)
        for (String key : data.get(0).keySet()) {
            headers.add(key);
        }

        StringBuilder sb = new StringBuilder();
        
        // Write Header
        for (int i = 0; i < headers.size(); i++) {
            sb.append(escape(headers.get(i)));
            if (i < headers.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("\n");

        // Write Rows
        for (Map<String, Object> row : data) {
            for (int i = 0; i < headers.size(); i++) {
                String key = headers.get(i);
                Object value = row.get(key);
                sb.append(escape(value != null ? value.toString() : ""));
                if (i < headers.size() - 1) {
                    sb.append(",");
                }
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    public static List<Map<String, Object>> parse(String csvContent) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (csvContent == null || csvContent.isBlank()) {
            return result;
        }

        String[] lines = csvContent.split("\\r?\\n");
        if (lines.length == 0) {
            return result;
        }

        List<String> headers = parseLine(lines[0]);
        
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().isEmpty()) continue;
            
            List<String> values = parseLine(line);
            Map<String, Object> row = new LinkedHashMap<>();
            
            for (int j = 0; j < headers.size(); j++) {
                if (j < values.size()) {
                    row.put(headers.get(j), values.get(j));
                } else {
                    row.put(headers.get(j), "");
                }
            }
            result.add(row);
        }

        return result;
    }

    private static String escape(String value) {
        if (value == null) return "";
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n");
        if (needsQuotes) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static List<String> parseLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    result.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(c);
                }
            }
        }
        result.add(current.toString());
        
        return result;
    }
}
