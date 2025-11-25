package scheduler.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DefaultDataProvider {

	private static final String RESOURCE_PATH = "/data/default.json";
	private static final CourseDefaults COURSE_DEFAULTS;
	private static final SeedData SEED_DATA;

	static {
		Map<String, Object> root = loadRoot();
		COURSE_DEFAULTS = CourseDefaults.from(root);
		SEED_DATA = SeedData.from(root, COURSE_DEFAULTS);
	}

	private DefaultDataProvider() {}

	public static CourseDefaults getCourseDefaults() {
		return COURSE_DEFAULTS;
	}

	public static SeedData getSeedData() {
		return SEED_DATA;
	}

	private static Map<String, Object> loadRoot() {
		try (
			InputStream is =
				DefaultDataProvider.class.getResourceAsStream(RESOURCE_PATH)
		) {
			if (is == null) {
				throw new IllegalStateException(
					"Unable to locate default data resource: " + RESOURCE_PATH
				);
			}
			String json = new String(is.readAllBytes(), StandardCharsets.UTF_8);
			Object parsed = SimpleJsonParser.parse(json);
			if (!(parsed instanceof Map)) {
				throw new IllegalStateException(
					"default.json must contain a JSON object root"
				);
			}
			@SuppressWarnings("unchecked")
			Map<String, Object> root = (Map<String, Object>) parsed;
			return root;
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to load default.json", ex);
		}
	}

	private static Map<String, Object> asObject(Object value, String path) {
		if (value == null) {
			throw new IllegalStateException("Missing JSON object for " + path);
		}
		if (!(value instanceof Map)) {
			throw new IllegalStateException("Expected JSON object at " + path);
		}
		@SuppressWarnings("unchecked")
		Map<String, Object> map = (Map<String, Object>) value;
		return map;
	}

	private static List<Object> asArray(Object value, String path) {
		if (value == null) {
			return Collections.emptyList();
		}
		if (!(value instanceof List)) {
			throw new IllegalStateException("Expected JSON array at " + path);
		}
		@SuppressWarnings("unchecked")
		List<Object> list = (List<Object>) value;
		return list;
	}

	private static String asString(Object value, String path) {
		if (value == null) {
			throw new IllegalStateException("Missing string for " + path);
		}
		if (!(value instanceof String)) {
			throw new IllegalStateException("Expected string at " + path);
		}
		return (String) value;
	}

	private static String asOptionalString(Object value) {
		if (value == null) {
			return null;
		}
		if (!(value instanceof String)) {
			throw new IllegalStateException(
				"Expected string, got " + value.getClass()
			);
		}
		return (String) value;
	}

	private static Integer asInteger(Object value, String path) {
		if (value == null) {
			return null;
		}
		if (value instanceof Number) {
			return ((Number) value).intValue();
		}
		if (value instanceof String) {
			return Integer.parseInt((String) value);
		}
		throw new IllegalStateException("Expected integer at " + path);
	}

	public static final class CourseDefaults {

		private final int durationMinutes;
		private final String color;
		private final String requiredRoomType;

		private CourseDefaults(
			int durationMinutes,
			String color,
			String requiredRoomType
		) {
			this.durationMinutes = durationMinutes;
			this.color = color;
			this.requiredRoomType = requiredRoomType;
		}

		public int getDurationMinutes() {
			return durationMinutes;
		}

		public String getColor() {
			return color;
		}

		public String getRequiredRoomType() {
			return requiredRoomType;
		}

		private static CourseDefaults from(Map<String, Object> root) {
			Map<String, Object> defaultsNode = asObject(
				root.get("defaults"),
				"defaults"
			);
			Map<String, Object> courseNode = asObject(
				defaultsNode.get("course"),
				"defaults.course"
			);
			Integer duration = asInteger(
				courseNode.get("durationMinutes"),
				"defaults.course.durationMinutes"
			);
			String color = asOptionalString(courseNode.get("color"));
			String roomType = asOptionalString(
				courseNode.get("requiredRoomType")
			);
			int resolvedDuration = duration != null ? duration : 60;
			String resolvedColor = color != null ? color : "#3498db";
			return new CourseDefaults(
				resolvedDuration,
				resolvedColor,
				roomType
			);
		}
	}

	public static final class SeedData {

		private final List<InstructorSeed> instructors;
		private final List<ClassroomSeed> classrooms;
		private final List<SectionSeed> sections;
		private final List<CourseSeed> courses;
		private final CourseDefaults courseDefaults;

		private SeedData(
			List<InstructorSeed> instructors,
			List<ClassroomSeed> classrooms,
			List<SectionSeed> sections,
			List<CourseSeed> courses,
			CourseDefaults courseDefaults
		) {
			this.instructors = instructors;
			this.classrooms = classrooms;
			this.sections = sections;
			this.courses = courses;
			this.courseDefaults = courseDefaults;
		}

		public List<InstructorSeed> getInstructors() {
			return instructors;
		}

		public List<ClassroomSeed> getClassrooms() {
			return classrooms;
		}

		public List<SectionSeed> getSections() {
			return sections;
		}

		public List<CourseSeed> getCourses() {
			return courses;
		}

		public CourseDefaults getCourseDefaults() {
			return courseDefaults;
		}

		private static SeedData from(
			Map<String, Object> root,
			CourseDefaults defaults
		) {
			Map<String, Object> seedNode = asObject(root.get("seed"), "seed");

			List<InstructorSeed> instructors = new ArrayList<>();
			for (Object obj : asArray(
				seedNode.get("instructors"),
				"seed.instructors"
			)) {
				Map<String, Object> node = asObject(obj, "seed.instructors[]");
				instructors.add(InstructorSeed.from(node));
			}

			List<ClassroomSeed> classrooms = new ArrayList<>();
			List<Object> classroomNodes = asArray(
				seedNode.get("classrooms"),
				"seed.classrooms"
			);
			for (int i = 0; i < classroomNodes.size(); i++) {
				Map<String, Object> node = asObject(
					classroomNodes.get(i),
					"seed.classrooms[" + i + "]"
				);
				String name = asString(
					node.get("name"),
					"seed.classrooms[" + i + "].name"
				);
				Integer capacity = asInteger(
					node.get("capacity"),
					"seed.classrooms[" + i + "].capacity"
				);
				String roomType = asOptionalString(node.get("roomType"));
				classrooms.add(
					new ClassroomSeed(
						name,
						capacity != null ? capacity : 0,
						roomType != null ? roomType : "LECTURE"
					)
				);
			}

			List<SectionSeed> sections = new ArrayList<>();
			List<Object> sectionNodes = asArray(
				seedNode.get("sections"),
				"seed.sections"
			);
			for (int i = 0; i < sectionNodes.size(); i++) {
				Map<String, Object> node = asObject(
					sectionNodes.get(i),
					"seed.sections[" + i + "]"
				);
				sections.add(SectionSeed.from(node, i));
			}

			List<CourseSeed> courses = new ArrayList<>();
			List<Object> courseNodes = asArray(
				seedNode.get("courses"),
				"seed.courses"
			);
			for (int i = 0; i < courseNodes.size(); i++) {
				Map<String, Object> node = asObject(
					courseNodes.get(i),
					"seed.courses[" + i + "]"
				);
				courses.add(CourseSeed.from(node, defaults, i));
			}

			return new SeedData(
				Collections.unmodifiableList(instructors),
				Collections.unmodifiableList(classrooms),
				Collections.unmodifiableList(sections),
				Collections.unmodifiableList(courses),
				defaults
			);
		}
	}

	public static final class InstructorSeed {

		private final String name;
		private final String username;

		private InstructorSeed(String name, String username) {
			this.name = name;
			this.username = username;
		}

		public String getName() {
			return name;
		}

		public String getUsername() {
			return username;
		}

		private static InstructorSeed from(Map<String, Object> node) {
			String name = asString(node.get("name"), "instructor.name");
			String username = asString(
				node.get("username"),
				"instructor.username"
			);
			return new InstructorSeed(name, username);
		}
	}

	public static final class ClassroomSeed {

		private final String name;
		private final int capacity;
		private final String roomType;

		private ClassroomSeed(String name, int capacity, String roomType) {
			this.name = name;
			this.capacity = capacity;
			this.roomType = roomType;
		}

		public String getName() {
			return name;
		}

		public int getCapacity() {
			return capacity;
		}

		public String getRoomType() {
			return roomType;
		}
	}

	public static final class SectionSeed {

		private final String name;
		private final int yearLevel;
		private final int semester;
		private final List<StudentSeed> students;

		private SectionSeed(
			String name,
			int yearLevel,
			int semester,
			List<StudentSeed> students
		) {
			this.name = name;
			this.yearLevel = yearLevel;
			this.semester = semester;
			this.students = students;
		}

		public String getName() {
			return name;
		}

		public int getYearLevel() {
			return yearLevel;
		}

		public int getSemester() {
			return semester;
		}

		public List<StudentSeed> getStudents() {
			return students;
		}

		private static SectionSeed from(Map<String, Object> node, int index) {
			String name = asString(
				node.get("name"),
				"seed.sections[" + index + "].name"
			);
			Integer yearLevel = asInteger(
				node.get("yearLevel"),
				"seed.sections[" + index + "].yearLevel"
			);
			Integer semester = asInteger(
				node.get("semester"),
				"seed.sections[" + index + "].semester"
			);

			List<StudentSeed> students = new ArrayList<>();
			List<Object> studentNodes = asArray(
				node.get("students"),
				"seed.sections[" + index + "].students"
			);
			for (Object obj : studentNodes) {
				Map<String, Object> sNode = asObject(obj, "student");
				students.add(StudentSeed.from(sNode));
			}

			return new SectionSeed(
				name,
				yearLevel != null ? yearLevel : 1,
				semester != null ? semester : 1,
				students
			);
		}
	}

	public static final class StudentSeed {

		private final String name;
		private final String studentId;

		private StudentSeed(String name, String studentId) {
			this.name = name;
			this.studentId = studentId;
		}

		public String getName() {
			return name;
		}

		public String getStudentId() {
			return studentId;
		}

		private static StudentSeed from(Map<String, Object> node) {
			String name = asString(node.get("name"), "student.name");
			String studentId = asString(
				node.get("studentId"),
				"student.studentId"
			);
			return new StudentSeed(name, studentId);
		}
	}

	public static final class CourseSeed {

		private final String name;
		private final int size;
		private final String color;
		private final String instructor;
		private final List<ScheduleSeed> schedules;

		private CourseSeed(
			String name,
			int size,
			String color,
			String instructor,
			List<ScheduleSeed> schedules
		) {
			this.name = name;
			this.size = size;
			this.color = color;
			this.instructor = instructor;
			this.schedules = schedules;
		}

		public String getName() {
			return name;
		}

		public int getSize() {
			return size;
		}

		public String getColor() {
			return color;
		}

		public String getInstructor() {
			return instructor;
		}

		public List<ScheduleSeed> getSchedules() {
			return schedules;
		}

		private static CourseSeed from(
			Map<String, Object> node,
			CourseDefaults defaults,
			int index
		) {
			String name = asString(
				node.get("name"),
				"seed.courses[" + index + "].name"
			);
			Integer size = asInteger(
				node.get("size"),
				"seed.courses[" + index + "].size"
			);
			String color = asOptionalString(node.get("color"));
			String instructor = asOptionalString(node.get("instructor"));
			List<ScheduleSeed> schedules = new ArrayList<>();
			List<Object> scheduleNodes = asArray(
				node.get("schedules"),
				"seed.courses[" + index + "].schedules"
			);
			for (int i = 0; i < scheduleNodes.size(); i++) {
				Map<String, Object> scheduleNode = asObject(
					scheduleNodes.get(i),
					"seed.courses[" + index + "].schedules[" + i + "]"
				);
				String days = asString(
					scheduleNode.get("days"),
					"seed.courses[" + index + "].schedules[" + i + "].days"
				);
				String time = asString(
					scheduleNode.get("time"),
					"seed.courses[" + index + "].schedules[" + i + "].time"
				);
				String room = asString(
					scheduleNode.get("room"),
					"seed.courses[" + index + "].schedules[" + i + "].room"
				);
				String section = asOptionalString(scheduleNode.get("section"));
				schedules.add(new ScheduleSeed(days, time, room, section));
			}
			String resolvedColor = color != null
				? color
				: defaults != null ? defaults.getColor() : "#3498db";
			return new CourseSeed(
				name,
				size != null ? size : 0,
				resolvedColor,
				instructor,
				Collections.unmodifiableList(schedules)
			);
		}
	}

	public static final class ScheduleSeed {

		private final String days;
		private final String time;
		private final String room;
		private final String section;

		private ScheduleSeed(String days, String time, String room, String section) {
			this.days = days;
			this.time = time;
			this.room = room;
			this.section = section;
		}

		public String getDays() {
			return days;
		}

		public String getTime() {
			return time;
		}

		public String getRoom() {
			return room;
		}

		public String getSection() {
			return section;
		}
	}

	private static final class SimpleJsonParser {

		private final String json;
		private int index;

		private SimpleJsonParser(String json) {
			this.json = json;
			this.index = 0;
		}

		static Object parse(String json) {
			return new SimpleJsonParser(json).parseValue();
		}

		private Object parseValue() {
			skipWhitespace();
			if (index >= json.length()) {
				throw new IllegalStateException("Unexpected end of JSON input");
			}
			char c = json.charAt(index);
			switch (c) {
				case '{':
					return parseObject();
				case '[':
					return parseArray();
				case '"':
					return parseString();
				case 't':
					return parseLiteral("true", Boolean.TRUE);
				case 'f':
					return parseLiteral("false", Boolean.FALSE);
				case 'n':
					return parseLiteral("null", null);
				default:
					if (c == '-' || Character.isDigit(c)) {
						return parseNumber();
					}
					throw new IllegalStateException(
						"Unexpected character '" + c + "' at position " + index
					);
			}
		}

		private Map<String, Object> parseObject() {
			expect('{');
			Map<String, Object> map = new LinkedHashMap<>();
			skipWhitespace();
			if (peek('}')) {
				expect('}');
				return map;
			}
			while (true) {
				String key = parseString();
				skipWhitespace();
				expect(':');
				Object value = parseValue();
				map.put(key, value);
				skipWhitespace();
				if (peek('}')) {
					expect('}');
					break;
				}
				expect(',');
			}
			return map;
		}

		private List<Object> parseArray() {
			expect('[');
			List<Object> list = new ArrayList<>();
			skipWhitespace();
			if (peek(']')) {
				expect(']');
				return list;
			}
			while (true) {
				list.add(parseValue());
				skipWhitespace();
				if (peek(']')) {
					expect(']');
					break;
				}
				expect(',');
			}
			return list;
		}

		private String parseString() {
			expect('"');
			StringBuilder sb = new StringBuilder();
			while (index < json.length()) {
				char c = json.charAt(index++);
				if (c == '"') {
					break;
				}
				if (c == '\\') {
					if (index >= json.length()) {
						throw new IllegalStateException(
							"Invalid escape sequence in JSON string"
						);
					}
					char esc = json.charAt(index++);
					switch (esc) {
						case '"':
						case '\\':
						case '/':
							sb.append(esc);
							break;
						case 'b':
							sb.append('\b');
							break;
						case 'f':
							sb.append('\f');
							break;
						case 'n':
							sb.append('\n');
							break;
						case 'r':
							sb.append('\r');
							break;
						case 't':
							sb.append('\t');
							break;
						case 'u':
							sb.append(parseUnicode());
							break;
						default:
							throw new IllegalStateException(
								"Unsupported escape character: \\" + esc
							);
					}
				} else {
					sb.append(c);
				}
			}
			return sb.toString();
		}

		private char parseUnicode() {
			if (index + 4 > json.length()) {
				throw new IllegalStateException(
					"Invalid unicode escape in JSON string"
				);
			}
			int codePoint = Integer.parseInt(
				json.substring(index, index + 4),
				16
			);
			index += 4;
			return (char) codePoint;
		}

		private Number parseNumber() {
			int start = index;
			if (json.charAt(index) == '-') {
				index++;
			}
			while (
				index < json.length() && Character.isDigit(json.charAt(index))
			) {
				index++;
			}
			boolean isFractional = false;
			if (index < json.length() && json.charAt(index) == '.') {
				isFractional = true;
				index++;
				while (
					index < json.length() &&
					Character.isDigit(json.charAt(index))
				) {
					index++;
				}
			}
			if (index < json.length()) {
				char c = json.charAt(index);
				if (c == 'e' || c == 'E') {
					isFractional = true;
					index++;
					if (index < json.length()) {
						char sign = json.charAt(index);
						if (sign == '+' || sign == '-') {
							index++;
						}
					}
					while (
						index < json.length() &&
						Character.isDigit(json.charAt(index))
					) {
						index++;
					}
				}
			}
			String number = json.substring(start, index);
			return isFractional
				? Double.parseDouble(number)
				: Long.parseLong(number);
		}

		private Object parseLiteral(String literal, Object value) {
			if (json.startsWith(literal, index)) {
				index += literal.length();
				return value;
			}
			throw new IllegalStateException(
				"Expected literal '" + literal + "'"
			);
		}

		private void skipWhitespace() {
			while (index < json.length()) {
				char c = json.charAt(index);
				if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
					index++;
				} else {
					break;
				}
			}
		}

		private boolean peek(char expected) {
			skipWhitespace();
			return index < json.length() && json.charAt(index) == expected;
		}

		private void expect(char expected) {
			skipWhitespace();
			if (index >= json.length() || json.charAt(index) != expected) {
				throw new IllegalStateException(
					"Expected '" + expected + "' at position " + index
				);
			}
			index++;
		}
	}
}
