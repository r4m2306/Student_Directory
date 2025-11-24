package scheduler.service;

import java.sql.SQLException;
import java.util.List;
import scheduler.dao.ClassroomDAO;
import scheduler.dao.ScheduleDAO;
import scheduler.dao.SectionDAO;
import scheduler.model.Classroom;
import scheduler.model.Schedule;
import scheduler.model.Section;

public class ScheduleService {

	private final ScheduleDAO scheduleDAO;
	private final ClassroomDAO classroomDAO;
	private final SectionDAO sectionDAO;

	public ScheduleService() {
		this.scheduleDAO = new ScheduleDAO();
		this.classroomDAO = new ClassroomDAO();
		this.sectionDAO = new SectionDAO();
	}

	public ValidationResult validatePlacement(
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) {
		return validatePlacement(
			sectionId,
			classroomId,
			dayOfWeek,
			startTime,
			endTime,
			-1
		);
	}

	public ValidationResult validatePlacement(
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime,
		int excludeScheduleId
	) {
		try {
			// Check 1: Capacity
			Section section = sectionDAO.findById(sectionId);
			Classroom classroom = classroomDAO.findById(classroomId);

			if (section == null || classroom == null) {
				return ValidationResult.DATABASE_ERROR;
			}

			if (section.getSize() > classroom.getCapacity()) {
				return ValidationResult.CAPACITY_EXCEEDED;
			}

			// Check 2: Room Type Mismatch
			if (
				section.getRequiredRoomType() != null &&
				!section.getRequiredRoomType().isEmpty()
			) {
				if (
					!section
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

			// Check 3: Section Busy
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

			// Check 4: Instructor Busy
			if (section.getInstructorId() > 0) {
				List<Schedule> instructorSchedules =
					scheduleDAO.findByInstructor(section.getInstructorId());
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
		int sectionId,
		int classroomId,
		int dayOfWeek,
		int startTime,
		int endTime
	) throws SQLException {
		Schedule schedule = new Schedule(
			sectionId,
			classroomId,
			dayOfWeek,
			startTime,
			endTime
		);
		scheduleDAO.insert(schedule);
	}

	public List<Schedule> getAllSchedules() throws SQLException {
		return scheduleDAO.findAll();
	}

	public void deleteSchedule(int id) throws SQLException {
		scheduleDAO.delete(id);
	}
}
