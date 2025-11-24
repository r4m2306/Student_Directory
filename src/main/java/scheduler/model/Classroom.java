package scheduler.model;

public class Classroom {

	private int id;
	private String name;
	private int capacity;
	private String roomType;

	public Classroom() {}

	public Classroom(int id, String name, int capacity, String roomType) {
		this.id = id;
		this.name = name;
		this.capacity = capacity;
		this.roomType = roomType;
	}

	public Classroom(String name, int capacity, String roomType) {
		this.name = name;
		this.capacity = capacity;
		this.roomType = roomType;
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

	public int getCapacity() {
		return capacity;
	}

	public void setCapacity(int capacity) {
		this.capacity = capacity;
	}

	public String getRoomType() {
		return roomType;
	}

	public void setRoomType(String roomType) {
		this.roomType = roomType;
	}

	@Override
	public String toString() {
		return name + " (" + capacity + ") - " + roomType;
	}
}
