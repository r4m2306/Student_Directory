package scheduler.service;

import java.sql.SQLException;
import java.util.List;
import scheduler.dao.ClassroomDAO;
import scheduler.dao.CourseDAO;
import scheduler.dao.InstructorDAO;
import scheduler.dao.ScheduleDAO;
import scheduler.model.Classroom;
import scheduler.model.Course;
import scheduler.model.Schedule;

public class ScheduleService {

	private final ScheduleDAO scheduleDAO;
	private final ClassroomDAO classroomDAO;
	private final CourseDAO courseDAO;
	private final InstructorDAO instructorDAO;

	public ScheduleService() {
		this.scheduleDAO = new ScheduleDAO();
		this.classroomDAO = new ClassroomDAO();
		this.courseDAO = new CourseDAO();
		this.instructorDAO = new InstructorDAO();
	}

	public ValidationResult validatePlacement(
		int courseId,
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) {
		return validatePlacement(
			courseId,
			sectionId,
			classroomId,
			dayOfWeek,
			startTime,
			endTime,
			-1
		);
	}

	public ValidationResult validatePlacement(
		int courseId,
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime,
		int excludeScheduleId
	) {
		try {
			// Check 1: Capacity
			Course course = courseDAO.findById(courseId);
			Classroom classroom = classroomDAO.findById(classroomId);

			if (course == null || classroom == null) {
				return ValidationResult.DATABASE_ERROR;
			}
			// Note: We are using Course size as the planned size.
			// If Section (Group) has a specific size, we might want to use that instead.
			if (course.getSize() > classroom.getCapacity()) {
				return ValidationResult.CAPACITY_EXCEEDED;
			}

			// Check 2: Room Type Mismatch
			if (
				course.getRequiredRoomType() != null &&
				!course.getRequiredRoomType().isEmpty()
			) {
				if (
					!course
						.getRequiredRoomType()
						.equalsIgnoreCase(classroom.getRoomType())
				) {
					return ValidationResult.ROOM_TYPE_MISMATCH;
				}
			}

			// Check 3: Room Occupied
			List<Schedule> roomSchedules = scheduleDAO.findByClassroom(
				classroomId
			);
			for (Schedule s : roomSchedules) {
				if (s.getId() == excludeScheduleId) continue; // Skip self
				if (
					s.getDayOfWeek() == dayOfWeek &&
					isOverlapping(
						s.getStartTime(),
						s.getEndTime(),
						startTime,
						endTime
					)
				) {
					return ValidationResult.ROOM_OCCUPIED;
				}
			}

			// Check 4: Section (Group) Busy
			if (sectionId > 0) {
				List<Schedule> sectionSchedules = scheduleDAO.findBySection(
					sectionId
				);
				for (Schedule s : sectionSchedules) {
					if (s.getId() == excludeScheduleId) continue; // Skip self
					if (
						s.getDayOfWeek() == dayOfWeek &&
						isOverlapping(
							s.getStartTime(),
							s.getEndTime(),
							startTime,
							endTime
						)
					) {
						return ValidationResult.SECTION_BUSY;
					}
				}
			}

			// Check 5: Instructor Busy
			if (course.getInstructorId() > 0) {
				List<Schedule> instructorSchedules =
					scheduleDAO.findByInstructor(course.getInstructorId());
				for (Schedule s : instructorSchedules) {
					if (s.getId() == excludeScheduleId) continue; // Skip self
					if (
						s.getDayOfWeek() == dayOfWeek &&
						isOverlapping(
							s.getStartTime(),
							s.getEndTime(),
							startTime,
							endTime
						)
					) {
						return ValidationResult.INSTRUCTOR_BUSY;
					}
				}
			}

			return ValidationResult.SUCCESS;
		} catch (SQLException e) {
			e.printStackTrace();
			return ValidationResult.DATABASE_ERROR;
		}
	}

	private boolean isOverlapping(int start1, int end1, int start2, int end2) {
		return start1 < end2 && start2 < end1;
	}

	public void createSchedule(
		int courseId,
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) throws SQLException {
		Schedule schedule = new Schedule(
			courseId,
			sectionId,
			classroomId,
			dayOfWeek,
			startTime,
			endTime
		);
		scheduleDAO.insert(schedule);
	}

	public void updateScheduleEndTime(int scheduleId, int newEndTime)
		throws SQLException {
		scheduleDAO.updateEndTime(scheduleId, newEndTime);
	}

	public List<Schedule> getAllSchedules() throws SQLException {
		List<Schedule> schedules = scheduleDAO.findAll();
		for (Schedule s : schedules) {
			Course course = courseDAO.findById(s.getCourseId());
			if (course != null && course.getInstructorId() > 0) {
				s.setInstructor(
					instructorDAO.findById(course.getInstructorId())
				);
			}
		}
		return schedules;
	}

	public List<Schedule> getSchedulesBySection(int sectionId)
		throws SQLException {
		return scheduleDAO.findBySection(sectionId);
	}

	public void deleteSchedule(int id) throws SQLException {
		scheduleDAO.delete(id);
	}
}
