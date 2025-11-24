package scheduler.model;

public class Schedule {

	private int id;
	private int sectionId;
	private int classroomId;
	private int dayOfWeek; // 1=Monday, 7=Sunday
	private int startTime; // Minutes from midnight
	private int endTime; // Minutes from midnight

	// Helper fields for UI convenience (optional, but useful)
	private Section section;
	private Classroom classroom;

	public Schedule() {}

	public Schedule(
		int id,
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) {
		this.id = id;
		this.sectionId = sectionId;
		this.classroomId = classroomId;
		this.dayOfWeek = dayOfWeek;
		this.startTime = startTime;
		this.endTime = endTime;
	}

	public Schedule(
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) {
		this.sectionId = sectionId;
		this.classroomId = classroomId;
		this.dayOfWeek = dayOfWeek;
		this.startTime = startTime;
		this.endTime = endTime;
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public int getSectionId() {
		return sectionId;
	}

	public void setSectionId(int sectionId) {
		this.sectionId = sectionId;
	}

	public int getClassroomId() {
		return classroomId;
	}

	public void setClassroomId(int classroomId) {
		this.classroomId = classroomId;
	}

	public int getDayOfWeek() {
		return dayOfWeek;
	}

	public void setDayOfWeek(int dayOfWeek) {
		this.dayOfWeek = dayOfWeek;
	}

	public int getStartTime() {
		return startTime;
	}

	public void setStartTime(int startTime) {
		this.startTime = startTime;
	}

	public int getEndTime() {
		return endTime;
	}

	public void setEndTime(int endTime) {
		this.endTime = endTime;
	}

	public Section getSection() {
		return section;
	}

	public void setSection(Section section) {
		this.section = section;
	}

	public Classroom getClassroom() {
		return classroom;
	}

	public void setClassroom(Classroom classroom) {
		this.classroom = classroom;
	}
}
