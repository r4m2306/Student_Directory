package scheduler.service;

public enum ValidationResult {
	SUCCESS,
	ROOM_OCCUPIED,
	SECTION_BUSY,
	CAPACITY_EXCEEDED,
	INVALID_TIME,
	DATABASE_ERROR,
}
