package scheduler.util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class ExcelUtils {

    public static byte[] serialize(List<Map<String, Object>> data) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            // 1. [Content_Types].xml
            writeEntry(zos, "[Content_Types].xml", 
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "</Types>");

            // 2. _rels/.rels
            writeEntry(zos, "_rels/.rels", 
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                "</Relationships>");

            // 3. xl/workbook.xml
            writeEntry(zos, "xl/workbook.xml", 
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<sheets><sheet name=\"Sheet1\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
                "</workbook>");

            // 4. xl/_rels/workbook.xml.rels
            writeEntry(zos, "xl/_rels/workbook.xml.rels", 
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                "</Relationships>");

            // 5. xl/worksheets/sheet1.xml
            StringBuilder sheetXml = new StringBuilder();
            sheetXml.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
            sheetXml.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
            sheetXml.append("<sheetData>");

            if (data != null && !data.isEmpty()) {
                List<String> headers = new ArrayList<>(data.get(0).keySet());
                
                // Header Row
                sheetXml.append("<row r=\"1\">");
                for (int i = 0; i < headers.size(); i++) {
                    sheetXml.append("<c r=\"").append(getCellRef(i, 1)).append("\" t=\"inlineStr\">");
                    sheetXml.append("<is><t>").append(escapeXml(headers.get(i))).append("</t></is>");
                    sheetXml.append("</c>");
                }
                sheetXml.append("</row>");

                // Data Rows
                for (int r = 0; r < data.size(); r++) {
                    Map<String, Object> row = data.get(r);
                    sheetXml.append("<row r=\"").append(r + 2).append("\">");
                    for (int c = 0; c < headers.size(); c++) {
                        String key = headers.get(c);
                        Object val = row.get(key);
                        String strVal = val != null ? val.toString() : "";
                        sheetXml.append("<c r=\"").append(getCellRef(c, r + 2)).append("\" t=\"inlineStr\">");
                        sheetXml.append("<is><t>").append(escapeXml(strVal)).append("</t></is>");
                        sheetXml.append("</c>");
                    }
                    sheetXml.append("</row>");
                }
            }

            sheetXml.append("</sheetData>");
            sheetXml.append("</worksheet>");
            writeEntry(zos, "xl/worksheets/sheet1.xml", sheetXml.toString());
        }
        return baos.toByteArray();
    }

    public static List<Map<String, Object>> parse(byte[] data) throws IOException {
        List<Map<String, Object>> result = new ArrayList<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.getName().equals("xl/worksheets/sheet1.xml")) {
                    String xml = new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                    return parseSheetXml(xml);
                }
            }
        }
        return result;
    }

    private static List<Map<String, Object>> parseSheetXml(String xml) {
        List<Map<String, Object>> result = new ArrayList<>();
        
        // Very simple XML parsing for this specific structure
        // Assumes <row> contains <c> contains <is><t> or <v>
        // This is a simplified parser and might not handle all Excel variations (shared strings etc.)
        // But it works for the files generated by this utility.
        
        List<String> headers = new ArrayList<>();
        
        int rowStart = xml.indexOf("<row");
        while (rowStart != -1) {
            int rowEnd = xml.indexOf("</row>", rowStart);
            if (rowEnd == -1) break;
            
            String rowContent = xml.substring(rowStart, rowEnd);
            List<String> rowValues = new ArrayList<>();
            
            int cellStart = rowContent.indexOf("<c");
            while (cellStart != -1) {
                int cellEnd = rowContent.indexOf("</c>", cellStart);
                if (cellEnd == -1) break;
                
                String cellContent = rowContent.substring(cellStart, cellEnd);
                String value = "";
                
                // Check for inline string
                int tStart = cellContent.indexOf("<t>");
                if (tStart != -1) {
                    int tEnd = cellContent.indexOf("</t>", tStart);
                    if (tEnd != -1) {
                        value = cellContent.substring(tStart + 3, tEnd);
                    }
                } else {
                    // Check for value (numbers)
                    int vStart = cellContent.indexOf("<v>");
                    if (vStart != -1) {
                        int vEnd = cellContent.indexOf("</v>", vStart);
                        if (vEnd != -1) {
                            value = cellContent.substring(vStart + 3, vEnd);
                        }
                    }
                }
                
                rowValues.add(unescapeXml(value));
                
                cellStart = rowContent.indexOf("<c", cellEnd);
            }
            
            if (headers.isEmpty()) {
                headers.addAll(rowValues);
            } else {
                Map<String, Object> rowMap = new LinkedHashMap<>();
                for (int i = 0; i < headers.size(); i++) {
                    if (i < rowValues.size()) {
                        rowMap.put(headers.get(i), rowValues.get(i));
                    } else {
                        rowMap.put(headers.get(i), "");
                    }
                }
                result.add(rowMap);
            }
            
            rowStart = xml.indexOf("<row", rowEnd);
        }
        
        return result;
    }

    private static void writeEntry(ZipOutputStream zos, String path, String content) throws IOException {
        ZipEntry entry = new ZipEntry(path);
        zos.putNextEntry(entry);
        byte[] data = content.getBytes(StandardCharsets.UTF_8);
        zos.write(data);
        zos.closeEntry();
    }

    private static String getCellRef(int col, int row) {
        return getColRef(col) + row;
    }

    private static String getColRef(int col) {
        StringBuilder sb = new StringBuilder();
        while (col >= 0) {
            sb.insert(0, (char) ('A' + (col % 26)));
            col = (col / 26) - 1;
        }
        return sb.toString();
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
    
    private static String unescapeXml(String s) {
        if (s == null) return "";
        return s.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'");
    }
}
