package scheduler.model;

public class Section {

	private int id;
	private String name;
	private int yearLevel;
	private int semester;
	private String color;
	private java.util.List<Student> students = new java.util.ArrayList<>();

	public Section() {}

	public Section(int id, String name, int yearLevel, int semester) {
		this.id = id;
		this.name = name;
		this.yearLevel = yearLevel;
		this.semester = semester;
	}

	public Section(String name, int yearLevel, int semester) {
		this.name = name;
		this.yearLevel = yearLevel;
		this.semester = semester;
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

	public int getYearLevel() {
		return yearLevel;
	}

	public void setYearLevel(int yearLevel) {
		this.yearLevel = yearLevel;
	}

	public int getSemester() {
		return semester;
	}

	public void setSemester(int semester) {
		this.semester = semester;
	}

	public String getColor() {
		return color;
	}

	public void setColor(String color) {
		this.color = color;
	}

	public java.util.List<Student> getStudents() {
		return students;
	}

	public void setStudents(java.util.List<Student> students) {
		this.students = students;
	}

	public int getStudentCount() {
		return students != null ? students.size() : 0;
	}

	@Override
	public String toString() {
		return name + " (Year " + yearLevel + ", Sem " + semester + ")";
	}

	public java.util.Map<String, Object> toMap() {
		java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
		map.put("name", name);
		map.put("yearLevel", yearLevel);
		map.put("semester", semester);
		map.put("color", color);
		return map;
	}

	public static Section fromMap(java.util.Map<String, Object> map) {
		String name = (String) map.get("name");
		int yearLevel = ((Number) map.get("yearLevel")).intValue();
		int semester = ((Number) map.get("semester")).intValue();
		Section section = new Section(name, yearLevel, semester);
		Object colorValue = map.get("color");
		if (colorValue instanceof String) {
			section.setColor((String) colorValue);
		}
		return section;
	}
}
