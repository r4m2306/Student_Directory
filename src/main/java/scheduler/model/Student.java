package scheduler.model;

public class Student {

	private int id;
	private String studentId; // e.g. "2025-001"
	private String name;
	private String yearLevel;
	private int sectionId; // FK to Section (Student Group)
	private String sectionName; // Helper for UI

	public Student() {}

	public Student(
		int id,
		String studentId,
		String name,
		String yearLevel,
		int sectionId
	) {
		this.id = id;
		this.studentId = studentId;
		this.name = name;
		this.yearLevel = yearLevel;
		this.sectionId = sectionId;
	}

	public Student(
		int id,
		String studentId,
		String name,
		String yearLevel,
		int sectionId,
		String sectionName
	) {
		this(id, studentId, name, yearLevel, sectionId);
		this.sectionName = sectionName;
	}

	public Student(
		String studentId,
		String name,
		String yearLevel,
		int sectionId
	) {
		this.studentId = studentId;
		this.name = name;
		this.yearLevel = yearLevel;
		this.sectionId = sectionId;
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getStudentId() {
		return studentId;
	}

	public void setStudentId(String studentId) {
		this.studentId = studentId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getYearLevel() {
		return yearLevel;
	}

	public void setYearLevel(String yearLevel) {
		this.yearLevel = yearLevel;
	}

	public int getSectionId() {
		return sectionId;
	}

	public void setSectionId(int sectionId) {
		this.sectionId = sectionId;
	}

	public String getSectionName() {
		return sectionName;
	}

	public void setSectionName(String sectionName) {
		this.sectionName = sectionName;
	}

	@Override
	public String toString() {
		return name + " (" + studentId + ")";
	}
}
