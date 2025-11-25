package scheduler.model;

public class Classroom {

	private int id;
	private String name;
	private int capacity;
	private String roomType;
	private String building;
	private String status;
	private String utilization;

	public Classroom() {}

	public Classroom(int id, String name, int capacity, String roomType, String building, String status, String utilization) {
		this.id = id;
		this.name = name;
		this.capacity = capacity;
		this.roomType = roomType;
		this.building = building;
		this.status = status;
		this.utilization = utilization;
	}

	public Classroom(String name, int capacity, String roomType, String building, String status, String utilization) {
		this.name = name;
		this.capacity = capacity;
		this.roomType = roomType;
		this.building = building;
		this.status = status;
		this.utilization = utilization;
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

	public String getBuilding() {
		return building;
	}

	public void setBuilding(String building) {
		this.building = building;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getUtilization() {
		return utilization;
	}

	public void setUtilization(String utilization) {
		this.utilization = utilization;
	}

	@Override
	public String toString() {
		return name + " (" + capacity + ") - " + roomType;
	}

	public java.util.Map<String, Object> toMap() {
		java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
		map.put("name", name);
		map.put("capacity", capacity);
		map.put("roomType", roomType);
		map.put("building", building);
		map.put("status", status);
		map.put("utilization", utilization);
		return map;
	}

	public static Classroom fromMap(java.util.Map<String, Object> map) {
		String name = (String) map.get("name");
		int capacity = ((Number) map.get("capacity")).intValue();
		String roomType = (String) map.get("roomType");
		String building = (String) map.get("building");
		String status = (String) map.get("status");
		String utilization = (String) map.get("utilization");
		
		return new Classroom(name, capacity, roomType, building, status, utilization);
	}
}
