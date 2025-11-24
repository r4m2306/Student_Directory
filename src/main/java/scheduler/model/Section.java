package scheduler.model;

public class Section {

	private int id;
	private String name;
	private int size;
	private int durationMinutes;

	public Section() {}

	public Section(int id, String name, int size, int durationMinutes) {
		this.id = id;
		this.name = name;
		this.size = size;
		this.durationMinutes = durationMinutes;
	}

	public Section(int id, String name, int size) {
		this(id, name, size, 60);
	}

	public Section(String name, int size, int durationMinutes) {
		this.name = name;
		this.size = size;
		this.durationMinutes = durationMinutes;
	}

	public Section(String name, int size) {
		this(name, size, 60);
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

	@Override
	public String toString() {
		return name + " (" + size + " students, " + durationMinutes + " min)";
	}
}
