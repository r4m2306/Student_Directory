package scheduler.model;

public class Section {

	private int id;
	private String name;
	private int size;
	private int durationMinutes;
	private String color;
	private int instructorId;
	private String requiredRoomType;

	public Section() {}

	public Section(
		int id,
		String name,
		int size,
		int durationMinutes,
		String color,
		int instructorId,
		String requiredRoomType
	) {
		this.id = id;
		this.name = name;
		this.size = size;
		this.durationMinutes = durationMinutes;
		this.color = color;
		this.instructorId = instructorId;
		this.requiredRoomType = requiredRoomType;
	}

	public Section(int id, String name, int size) {
		this(id, name, size, 60, "#3498db", 0, null);
	}

	public Section(String name, int size, int durationMinutes, String color) {
		this.name = name;
		this.size = size;
		this.durationMinutes = durationMinutes;
		this.color = color;
	}

	public Section(String name, int size) {
		this(name, size, 60, "#3498db");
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

	public int getDurationMinutes() {
		return durationMinutes;
	}

	public void setDurationMinutes(int durationMinutes) {
		this.durationMinutes = durationMinutes;
	}

	public String getColor() {
		return color;
	}

	public void setColor(String color) {
		this.color = color;
	}

	public int getInstructorId() {
		return instructorId;
	}

	public void setInstructorId(int instructorId) {
		this.instructorId = instructorId;
	}

	public String getRequiredRoomType() {
		return requiredRoomType;
	}

	public void setRequiredRoomType(String requiredRoomType) {
		this.requiredRoomType = requiredRoomType;
	}

	@Override
	public String toString() {
		return name + " (" + size + " students, " + durationMinutes + " min)";
	}
}
