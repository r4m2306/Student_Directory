package scheduler.model;

public class Schedule {

	private int id;
	private int courseId; // Was sectionId
	private int sectionId; // Student Group
	private int classroomId;
	private int dayOfWeek; // 1=Monday, 7=Sunday
	private int startTime; // Minutes from midnight
	private int endTime; // Minutes from midnight

	// Helper fields for UI convenience
	private Course course;
	private Section section; // Student Group
	private Classroom classroom;
	private Instructor instructor;

	public Schedule() {}

	public Schedule(
		int id,
		int courseId,
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) {
		this.id = id;
		this.courseId = courseId;
		this.sectionId = sectionId;
		this.classroomId = classroomId;
		this.dayOfWeek = dayOfWeek;
		this.startTime = startTime;
		this.endTime = endTime;
	}

	public Schedule(
		int courseId,
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) {
		this.courseId = courseId;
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

	public int getCourseId() {
		return courseId;
	}

	public void setCourseId(int courseId) {
		this.courseId = courseId;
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

	public Course getCourse() {
		return course;
	}

	public void setCourse(Course course) {
		this.course = course;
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

	public Instructor getInstructor() {
		return instructor;
	}

	public void setInstructor(Instructor instructor) {
		this.instructor = instructor;
	}
}
