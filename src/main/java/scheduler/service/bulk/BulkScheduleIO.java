package scheduler.service.bulk;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Utility for reading and writing schedule tables in CSV or Excel formats.
 */
public final class BulkScheduleIO {

	private static final Charset UTF8 = StandardCharsets.UTF_8;
	private static final String[] CSV_EXTENSIONS = { ".csv" };
	private static final String[] XLSX_EXTENSIONS = { ".xlsx" };
	private static final String XLSX_NS_MAIN =
		"http://schemas.openxmlformats.org/spreadsheetml/2006/main";
	private static final String XLSX_SHEET_ENTRY = "xl/worksheets/sheet1.xml";
	private static final DateTimeFormatter ISO_OFFSET =
		DateTimeFormatter.ISO_OFFSET_DATE_TIME;

	private BulkScheduleIO() {}

	public enum Format {
		CSV,
		XLSX,
	}

	public static Table read(Path path) throws IOException {
		Objects.requireNonNull(path, "path");
		Format format = detectFormat(path);
		return switch (format) {
			case CSV -> readCsv(path);
			case XLSX -> readXlsx(path);
		};
	}

	public static void write(
		Path path,
		List<String> headers,
		List<List<String>> rows
	) throws IOException {
		Objects.requireNonNull(path, "path");
		Objects.requireNonNull(headers, "headers");
		Objects.requireNonNull(rows, "rows");
		Format format = detectFormat(path);
		switch (format) {
			case CSV -> writeCsv(path, headers, rows);
			case XLSX -> writeXlsx(path, headers, rows);
		}
	}

	public record Table(Format format, List<String> headers, List<Row> rows) {
		public Table {
			format = Objects.requireNonNull(format, "format");
			headers = List.copyOf(headers);
			rows = List.copyOf(rows);
		}
	}

	public record Row(int rowNumber, List<String> values) {
		public Row {
			values = List.copyOf(values);
		}
	}

	private static Format detectFormat(Path path) {
		String filename = path
			.getFileName()
			.toString()
			.toLowerCase(Locale.ROOT);
		if (endsWith(filename, CSV_EXTENSIONS)) {
			return Format.CSV;
		}
		if (endsWith(filename, XLSX_EXTENSIONS)) {
			return Format.XLSX;
		}
		throw new IllegalArgumentException(
			"Unsupported file format: " + filename
		);
	}

	private static boolean endsWith(String filename, String[] extensions) {
		for (String ext : extensions) {
			if (filename.endsWith(ext)) {
				return true;
			}
		}
		return false;
	}

	private static Table readCsv(Path path) throws IOException {
		try (BufferedReader reader = Files.newBufferedReader(path, UTF8)) {
			String line;
			int lineNumber = 0;
			List<String> headers = Collections.emptyList();
			List<Row> rows = new ArrayList<>();
			while ((line = reader.readLine()) != null) {
				lineNumber++;
				String sanitized = stripBom(lineNumber, line);
				List<String> values = parseCsvLine(sanitized);
				boolean blank = values.stream().allMatch(String::isBlank);
				if (headers.isEmpty()) {
					if (blank) {
						continue;
					}
					headers = values.stream().map(String::trim).toList();
					continue;
				}
				if (blank) {
					continue;
				}
				rows.add(new Row(lineNumber, values));
			}
			return new Table(Format.CSV, headers, rows);
		}
	}

	private static Table readXlsx(Path path) throws IOException {
		byte[] sheetBytes = readZipEntry(path, XLSX_SHEET_ENTRY);
		if (sheetBytes == null) {
			throw new IOException("Worksheet data not found in file: " + path);
		}
		Document document = parseWorksheet(sheetBytes);
		NodeList rowNodes = document.getElementsByTagNameNS(
			XLSX_NS_MAIN,
			"row"
		);
		List<String> headers = Collections.emptyList();
		List<Row> dataRows = new ArrayList<>();
		boolean headerCaptured = false;
		for (int index = 0; index < rowNodes.getLength(); index++) {
			Element rowElement = (Element) rowNodes.item(index);
			List<String> rawValues = extractRowValues(rowElement);
			boolean blank = rawValues.stream().allMatch(String::isBlank);
			if (blank) {
				continue;
			}
			int rowNumber = parseRowNumber(
				rowElement.getAttribute("r"),
				index + 1
			);
			List<String> trimmedValues = rawValues
				.stream()
				.map(value -> value == null ? "" : value.trim())
				.toList();
			if (!headerCaptured) {
				headers = trimmedValues;
				headerCaptured = true;
			} else {
				dataRows.add(new Row(rowNumber, trimmedValues));
			}
		}
		return new Table(Format.XLSX, headers, dataRows);
	}

	private static void writeCsv(
		Path path,
		List<String> headers,
		List<List<String>> rows
	) throws IOException {
		Path parent = path.toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		try (
			BufferedWriter writer = Files.newBufferedWriter(
				path,
				UTF8,
				StandardOpenOption.CREATE,
				StandardOpenOption.TRUNCATE_EXISTING
			)
		) {
			writer.write(toCsvLine(headers));
			writer.newLine();
			for (List<String> row : rows) {
				writer.write(toCsvLine(row));
				writer.newLine();
			}
		}
	}

	private static void writeXlsx(
		Path path,
		List<String> headers,
		List<List<String>> rows
	) throws IOException {
		Path parent = path.toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		try (
			OutputStream outputStream = Files.newOutputStream(
				path,
				StandardOpenOption.CREATE,
				StandardOpenOption.TRUNCATE_EXISTING
			);
			ZipOutputStream zip = new ZipOutputStream(outputStream, UTF8)
		) {
			writeZipEntry(zip, "[Content_Types].xml", contentTypesXml());
			writeZipEntry(zip, "_rels/.rels", rootRelsXml());
			writeZipEntry(zip, "docProps/app.xml", appPropsXml());
			writeZipEntry(zip, "docProps/core.xml", corePropsXml());
			writeZipEntry(zip, "xl/workbook.xml", workbookXml());
			writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml());
			writeZipEntry(zip, "xl/styles.xml", stylesXml());
			writeZipEntry(zip, XLSX_SHEET_ENTRY, sheetXml(headers, rows));
		}
	}

	private static byte[] readZipEntry(Path path, String entryName)
		throws IOException {
		try (
			InputStream input = Files.newInputStream(path);
			ZipInputStream zip = new ZipInputStream(input, UTF8)
		) {
			ZipEntry entry;
			while ((entry = zip.getNextEntry()) != null) {
				if (entryName.equals(entry.getName())) {
					ByteArrayOutputStream buffer = new ByteArrayOutputStream();
					zip.transferTo(buffer);
					return buffer.toByteArray();
				}
			}
			return null;
		}
	}

	private static Document parseWorksheet(byte[] data) throws IOException {
		try {
			DocumentBuilderFactory factory =
				DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			factory.setFeature(
				"http://apache.org/xml/features/disallow-doctype-decl",
				true
			);
			DocumentBuilder builder = factory.newDocumentBuilder();
			return builder.parse(new ByteArrayInputStream(data));
		} catch (ParserConfigurationException | SAXException ex) {
			throw new IOException("Unable to parse worksheet XML", ex);
		}
	}

	private static List<String> extractRowValues(Element rowElement) {
		NodeList cells = rowElement.getElementsByTagNameNS(XLSX_NS_MAIN, "c");
		List<String> values = new ArrayList<>(cells.getLength());
		int nextIndex = 0;
		for (int i = 0; i < cells.getLength(); i++) {
			Element cell = (Element) cells.item(i);
			int columnIndex = columnRefToIndex(cell.getAttribute("r"));
			while (nextIndex < columnIndex) {
				values.add("");
				nextIndex++;
			}
			values.add(readCellValue(cell));
			nextIndex = columnIndex + 1;
		}
		return values;
	}

	private static String readCellValue(Element cell) {
		String type = cell.getAttribute("t");
		if ("inlineStr".equalsIgnoreCase(type)) {
			NodeList inlineList = cell.getElementsByTagNameNS(
				XLSX_NS_MAIN,
				"t"
			);
			if (inlineList.getLength() == 0) {
				return "";
			}
			return inlineList.item(0).getTextContent();
		}
		NodeList valueNodes = cell.getElementsByTagNameNS(XLSX_NS_MAIN, "v");
		if (valueNodes.getLength() == 0) {
			return "";
		}
		return valueNodes.item(0).getTextContent();
	}

	private static int columnRefToIndex(String reference) {
		if (reference == null || reference.isBlank()) {
			return 0;
		}
		int index = 0;
		for (int i = 0; i < reference.length(); i++) {
			char ch = reference.charAt(i);
			if (Character.isLetter(ch)) {
				index = index * 26 + (Character.toUpperCase(ch) - 'A' + 1);
			} else {
				break;
			}
		}
		return Math.max(index - 1, 0);
	}

	private static int parseRowNumber(String attribute, int fallback) {
		if (attribute == null || attribute.isBlank()) {
			return fallback;
		}
		StringBuilder digits = new StringBuilder(attribute.length());
		for (int i = 0; i < attribute.length(); i++) {
			char ch = attribute.charAt(i);
			if (Character.isDigit(ch)) {
				digits.append(ch);
			}
		}
		if (digits.length() == 0) {
			return fallback;
		}
		try {
			return Integer.parseInt(digits.toString());
		} catch (NumberFormatException ex) {
			return fallback;
		}
	}

	private static List<String> parseCsvLine(String line) {
		List<String> values = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		boolean inQuotes = false;
		for (int index = 0; index < line.length(); index++) {
			char ch = line.charAt(index);
			if (inQuotes) {
				if (ch == '"') {
					boolean doubledQuote =
						index + 1 < line.length() &&
						line.charAt(index + 1) == '"';
					if (doubledQuote) {
						current.append('"');
						index++;
					} else {
						inQuotes = false;
					}
				} else {
					current.append(ch);
				}
			} else if (ch == '"') {
				inQuotes = true;
			} else if (ch == ',') {
				values.add(current.toString());
				current.setLength(0);
			} else {
				current.append(ch);
			}
		}
		values.add(current.toString());
		return values;
	}

	private static String toCsvLine(List<String> values) {
		StringBuilder builder = new StringBuilder();
		for (int index = 0; index < values.size(); index++) {
			if (index > 0) {
				builder.append(',');
			}
			builder.append(escapeCsv(values.get(index)));
		}
		return builder.toString();
	}

	private static String escapeCsv(String value) {
		if (value == null) {
			return "";
		}
		boolean hasSpecial =
			value.contains(",") ||
			value.contains("\"") ||
			value.contains("\n") ||
			value.contains("\r");
		String sanitized = value.replace("\"", "\"\"");
		return hasSpecial ? '"' + sanitized + '"' : sanitized;
	}

	private static String sheetXml(
		List<String> headers,
		List<List<String>> rows
	) {
		StringBuilder builder = new StringBuilder();
		builder.append(
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
		);
		builder
			.append("<worksheet xmlns=\"")
			.append(XLSX_NS_MAIN)
			.append(
				"\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
			);
		builder.append("<sheetData>");
		int rowNumber = 1;
		appendSheetRow(builder, rowNumber++, headers);
		for (List<String> row : rows) {
			appendSheetRow(builder, rowNumber++, row);
		}
		builder.append("</sheetData></worksheet>");
		return builder.toString();
	}

	private static void appendSheetRow(
		StringBuilder builder,
		int rowNumber,
		List<String> values
	) {
		builder.append("<row r=\"").append(rowNumber).append("\">");
		for (int column = 0; column < values.size(); column++) {
			String value = values.get(column);
			String cellRef = columnRef(column) + rowNumber;
			builder
				.append("<c r=\"")
				.append(cellRef)
				.append("\" t=\"inlineStr\"><is><t>")
				.append(escapeXml(value))
				.append("</t></is></c>");
		}
		builder.append("</row>");
	}

	private static String columnRef(int index) {
		StringBuilder builder = new StringBuilder();
		int current = index + 1;
		while (current > 0) {
			int remainder = (current - 1) % 26;
			builder.insert(0, (char) ('A' + remainder));
			current = (current - 1) / 26;
		}
		return builder.toString();
	}

	private static String escapeXml(String value) {
		if (value == null) {
			return "";
		}
		StringBuilder builder = new StringBuilder(value.length());
		for (int i = 0; i < value.length(); i++) {
			char ch = value.charAt(i);
			builder.append(
				switch (ch) {
					case '&' -> "&amp;";
					case '<' -> "&lt;";
					case '>' -> "&gt;";
					case '\"' -> "&quot;";
					case '\'' -> "&apos;";
					default -> String.valueOf(ch);
				}
			);
		}
		return builder.toString();
	}

	private static void writeZipEntry(
		ZipOutputStream zip,
		String name,
		String content
	) throws IOException {
		ZipEntry entry = new ZipEntry(name);
		zip.putNextEntry(entry);
		zip.write(content.getBytes(UTF8));
		zip.closeEntry();
	}

	private static String contentTypesXml() {
		return (
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
			"<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
			"<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
			"<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
			"<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
			"<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
			"<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>" +
			"<Override PartName=\"/docProps/app.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.extended-properties+xml\"/>" +
			"<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
			"</Types>"
		);
	}

	private static String rootRelsXml() {
		return (
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
			"<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
			"<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
			"<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>" +
			"<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties\" Target=\"docProps/app.xml\"/>" +
			"</Relationships>"
		);
	}

	private static String workbookXml() {
		return (
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
			"<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
			"<sheets><sheet name=\"Bookings\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
			"</workbook>"
		);
	}

	private static String workbookRelsXml() {
		return (
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
			"<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
			"<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
			"<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
			"</Relationships>"
		);
	}

	private static String stylesXml() {
		return (
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
			"<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
			"<fonts count=\"1\"><font><sz val=\"11\"/><color theme=\"1\"/><name val=\"Calibri\"/><family val=\"2\"/></font></fonts>" +
			"<fills count=\"1\"><fill><patternFill patternType=\"none\"/></fill></fills>" +
			"<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
			"<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
			"<cellXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/></cellXfs>" +
			"<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
			"</styleSheet>"
		);
	}

	private static String appPropsXml() {
		return (
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
			"<Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\" " +
			"xmlns:vt=\"http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes\">" +
			"<Application>Scheduler System</Application>" +
			"<DocSecurity>0</DocSecurity>" +
			"<ScaleCrop>false</ScaleCrop>" +
			"<Company></Company>" +
			"<LinksUpToDate>false</LinksUpToDate>" +
			"<SharedDoc>false</SharedDoc>" +
			"<HyperlinksChanged>false</HyperlinksChanged>" +
			"<AppVersion>1.0</AppVersion>" +
			"</Properties>"
		);
	}

	private static String corePropsXml() {
		String timestamp = ISO_OFFSET.format(
			OffsetDateTime.now(ZoneOffset.UTC)
		);
		return (
			"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
			"<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" " +
			"xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" " +
			"xmlns:dcmitype=\"http://purl.org/dc/dcmitype/\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">" +
			"<dc:creator>Scheduler System</dc:creator>" +
			"<cp:lastModifiedBy>Scheduler System</cp:lastModifiedBy>" +
			"<dcterms:created xsi:type=\"dcterms:W3CDTF\">" +
			timestamp +
			"</dcterms:created>" +
			"<dcterms:modified xsi:type=\"dcterms:W3CDTF\">" +
			timestamp +
			"</dcterms:modified>" +
			"</cp:coreProperties>"
		);
	}

	private static String stripBom(int lineNumber, String text) {
		if (
			lineNumber == 1 &&
			text != null &&
			!text.isEmpty() &&
			text.charAt(0) == '\uFEFF'
		) {
			return text.substring(1);
		}
		return text;
	}
}
