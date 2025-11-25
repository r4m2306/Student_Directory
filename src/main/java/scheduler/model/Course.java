package scheduler.model;

import scheduler.config.DefaultDataProvider;
import scheduler.config.DefaultDataProvider.CourseDefaults;

public class Course {

	private int id;
	private String name;
	private int size;
	private String color;
	private User instructor;
	private String requiredRoomType;

	private static final CourseDefaults DEFAULTS =
		DefaultDataProvider.getCourseDefaults();

	public Course() {}

	public Course(
		int id,
		String name,
		int size,
		String color,
		User instructor,
		String requiredRoomType
	) {
		this.id = id;
		this.name = name;
		this.size = size;
		this.color = color;
		this.instructor = instructor;
		this.requiredRoomType = requiredRoomType;
	}

	public Course(int id, String name, int size) {
		this(
			id,
			name,
			size,
			DEFAULTS.getColor(),
			null,
			DEFAULTS.getRequiredRoomType()
		);
	}

	public Course(String name, int size, String color) {
		this(0, name, size, color, null, DEFAULTS.getRequiredRoomType());
	}

	public Course(String name, int size) {
		this(name, size, DEFAULTS.getColor());
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public int getSize() {
		return size;
	}

	public void setSize(int size) {
		this.size = size;
	}

	public String getColor() {
		if (color == null || color.isEmpty()) {
			color = DEFAULTS.getColor() != null
				? DEFAULTS.getColor()
				: "#" + String.format("%06X", (int) (Math.random() * 0xFFFFFF));
		}
		return color;
	}

	public void setColor(String color) {
		this.color = color;
	}

	public User getInstructor() {
		return instructor;
	}

	public void setInstructor(User instructor) {
		this.instructor = instructor;
	}

	public String getRequiredRoomType() {
		return requiredRoomType;
	}

	public void setRequiredRoomType(String requiredRoomType) {
		this.requiredRoomType = requiredRoomType;
	}

	@Override
	public String toString() {
		return (
			name +
			(instructor != null ? " (" + instructor.getDisplayName() + ")" : "")
		);
	}

	public java.util.Map<String, Object> toMap() {
		java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
		map.put("name", name);
		map.put("size", size);
		map.put("color", color);
		if (instructor != null) {
			map.put("instructor", instructor.getUsername());
		}
		map.put("requiredRoomType", requiredRoomType);
		return map;
	}

	public static Course fromMap(java.util.Map<String, Object> map) {
		String name = (String) map.get("name");
		int size = ((Number) map.get("size")).intValue();
		String color = (String) map.get("color");
		String requiredRoomType = (String) map.get("requiredRoomType");
		
		Course course = new Course(name, size, color);
		if (requiredRoomType != null) {
			course.setRequiredRoomType(requiredRoomType);
		}
		// Note: Instructor needs to be resolved separately by username
		return course;
	}
}
