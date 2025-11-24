package scheduler.model;

public class Section {

	private int id;
	private String name;
	private String yearLevel;

	public Section() {}

	public Section(int id, String name, String yearLevel) {
		this.id = id;
		this.name = name;
		this.yearLevel = yearLevel;
	}

	public Section(String name, String yearLevel) {
		this.name = name;
		this.yearLevel = yearLevel;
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

	public String getYearLevel() {
		return yearLevel;
	}

	public void setYearLevel(String yearLevel) {
		this.yearLevel = yearLevel;
	}

	@Override
	public String toString() {
		return name + " (" + yearLevel + ")";
	}
}
