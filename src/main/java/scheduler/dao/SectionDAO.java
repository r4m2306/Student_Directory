package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Section;

public class SectionDAO {

	public void insert(Section section) throws SQLException {
		String sql =
			"INSERT INTO sections(name, year_level, semester, color) VALUES(?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, section.getName());
			pstmt.setInt(2, section.getYearLevel());
			pstmt.setInt(3, section.getSemester());
			pstmt.setString(4, section.getColor());
			pstmt.executeUpdate();
		}
	}

	public List<Section> findAll() throws SQLException {
		String sql = "SELECT id, name, year_level, semester, color FROM sections";
		List<Section> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				Section section = new Section(
					rs.getInt("id"),
					rs.getString("name"),
					rs.getInt("year_level"),
					rs.getInt("semester")
				);
				section.setColor(rs.getString("color"));
				// Populate students
				section.setStudents(
					findStudentsBySectionId(conn, section.getId())
				);
				list.add(section);
			}
		}
		return list;
	}

	private List<scheduler.model.Student> findStudentsBySectionId(
		Connection conn,
		int sectionId
	) throws SQLException {
		String sql =
			"SELECT id, student_id, name, year_level, section_id FROM students WHERE section_id = ?";
		List<scheduler.model.Student> students = new ArrayList<>();
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setInt(1, sectionId);
			try (ResultSet rs = pstmt.executeQuery()) {
				while (rs.next()) {
					students.add(
						new scheduler.model.Student(
							rs.getInt("id"),
							rs.getString("student_id"),
							rs.getString("name"),
							String.valueOf(rs.getInt("year_level")), // Convert int to String for now as Student model uses String
							rs.getInt("section_id")
						)
					);
				}
			}
		}
		return students;
	}

	public void delete(int id) throws SQLException {
		String sql = "DELETE FROM sections WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	public Section findById(int id) throws SQLException {
		String sql =
			"SELECT id, name, year_level, semester, color FROM sections WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					Section section = new Section(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("year_level"),
						rs.getInt("semester")
					);
					section.setColor(rs.getString("color"));
					section.setStudents(
						findStudentsBySectionId(conn, section.getId())
					);
					return section;
				}
			}
		}
		return null;
	}

	public void update(Section section) throws SQLException {
		String sql =
			"UPDATE sections SET name = ?, year_level = ?, semester = ?, color = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, section.getName());
			pstmt.setInt(2, section.getYearLevel());
			pstmt.setInt(3, section.getSemester());
			pstmt.setString(4, section.getColor());
			pstmt.setInt(5, section.getId());
			pstmt.executeUpdate();
		}
	}

	public Section findByName(String name) throws SQLException {
		String sql = "SELECT id, name, year_level, semester, color FROM sections WHERE name = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, name);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					Section section = new Section(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getInt("year_level"),
						rs.getInt("semester")
					);
					section.setColor(rs.getString("color"));
					section.setStudents(
						findStudentsBySectionId(conn, section.getId())
					);
					return section;
				}
			}
		}
		return null;
	}
}
