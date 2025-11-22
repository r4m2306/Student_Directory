package scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a class section with only the essential roster attributes.
 */
public final class ClassSection implements Serializable {

	@Serial
	private static final long serialVersionUID = 1L;

	private final UUID id;
	private final UUID semesterId;
	private final String name;
	private final String adviserUsername;
	private final LinkedHashMap<String, String> students;

	ClassSection(
		UUID id,
		UUID semesterId,
		String name,
		String adviserUsername,
		List<String> students
	) {
		this.id = Objects.requireNonNull(id, "id");
		this.semesterId = Objects.requireNonNull(semesterId, "semesterId");
		this.name = sanitizeName(name);
		this.adviserUsername = Objects.requireNonNull(
			adviserUsername,
			"adviserUsername"
		);
		this.students = new LinkedHashMap<>();
		if (students != null) {
			students.forEach(this::addStudentInternal);
		}
	}

	public static ClassSection create(
		UUID semesterId,
		String name,
		String adviserUsername
	) {
		return new ClassSection(
			UUID.randomUUID(),
			semesterId,
			sanitizeName(name),
			Objects.requireNonNull(adviserUsername, "adviserUsername"),
			List.of()
		);
	}

	public static ClassSection restore(
		UUID id,
		UUID semesterId,
		String name,
		String adviserUsername,
		List<String> students
	) {
		return new ClassSection(
			id,
			semesterId,
			sanitizeName(name),
			Objects.requireNonNull(adviserUsername, "adviserUsername"),
			students
		);
	}

	public UUID getId() {
		return id;
	}

	public UUID getSemesterId() {
		return semesterId;
	}

	public String getName() {
		return name;
	}

	public String getAdviserUsername() {
		return adviserUsername;
	}

	public List<String> getStudents() {
		return Collections.unmodifiableList(new ArrayList<>(students.values()));
	}

	public int studentCount() {
		return students.size();
	}

	public boolean includesStudent(String username) {
		String key = normalizeStudentKey(username);
		return key != null && students.containsKey(key);
	}

	public ClassSection rename(String newName) {
		return new ClassSection(
			id,
			semesterId,
			sanitizeName(newName),
			adviserUsername,
			new ArrayList<>(students.values())
		);
	}

	public ClassSection reassignAdviser(String newAdviserUsername) {
		return new ClassSection(
			id,
			semesterId,
			name,
			Objects.requireNonNull(newAdviserUsername, "newAdviserUsername"),
			new ArrayList<>(students.values())
		);
	}

	public ClassSection addStudent(String username) {
		if (username == null) {
			return this;
		}
		LinkedHashMap<String, String> updated = cloneStudents();
		addStudentInternal(updated, username);
		return new ClassSection(
			id,
			semesterId,
			name,
			adviserUsername,
			new ArrayList<>(updated.values())
		);
	}

	public ClassSection removeStudent(String username) {
		if (username == null) {
			return this;
		}
		String key = normalizeStudentKey(username);
		if (key == null || !students.containsKey(key)) {
			return this;
		}
		LinkedHashMap<String, String> updated = cloneStudents();
		updated.remove(key);
		return new ClassSection(
			id,
			semesterId,
			name,
			adviserUsername,
			new ArrayList<>(updated.values())
		);
	}

	public ClassSection replaceStudents(List<String> usernames) {
		return new ClassSection(
			id,
			semesterId,
			name,
			adviserUsername,
			usernames
		);
	}

	@Override
	public String toString() {
		return name;
	}

	private LinkedHashMap<String, String> cloneStudents() {
		return new LinkedHashMap<>(students);
	}

	private static String sanitizeName(String value) {
		String sanitized = Objects.requireNonNull(value, "name").trim();
		if (sanitized.isEmpty()) {
			throw new IllegalArgumentException("name is required");
		}
		return sanitized;
	}

	private void addStudentInternal(String username) {
		addStudentInternal(this.students, username);
	}

	private static void addStudentInternal(
		Map<String, String> target,
		String username
	) {
		String key = normalizeStudentKey(username);
		if (key == null || target.containsKey(key)) {
			return;
		}
		target.put(key, username);
	}

	private static String normalizeStudentKey(String username) {
		if (username == null) {
			return null;
		}
		return username.trim().toLowerCase(Locale.ROOT);
	}
}
