package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Student;

public class StudentDAO {

	public void insert(Student student) throws SQLException {
		String sql =
			"INSERT INTO students(student_id, name, year_level, section_id) VALUES(?, ?, ?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, student.getStudentId());
			pstmt.setString(2, student.getName());
			pstmt.setString(3, student.getYearLevel());
			if (student.getSectionId() > 0) {
				pstmt.setInt(4, student.getSectionId());
			} else {
				pstmt.setNull(4, Types.INTEGER);
			}
			pstmt.executeUpdate();
		}
	}

	public List<Student> findAll() throws SQLException {
		String sql =
			"SELECT s.id, s.student_id, s.name, s.year_level, s.section_id, sec.name as section_name " +
			"FROM students s " +
			"LEFT JOIN sections sec ON s.section_id = sec.id";
		List<Student> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(
					new Student(
						rs.getInt("id"),
						rs.getString("student_id"),
						rs.getString("name"),
						rs.getString("year_level"),
						rs.getInt("section_id"),
						rs.getString("section_name")
					)
				);
			}
		}
		return list;
	}

	public void delete(int id) throws SQLException {
		String sql = "DELETE FROM students WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			pstmt.executeUpdate();
		}
	}

	public Student findById(int id) throws SQLException {
		String sql =
			"SELECT id, student_id, name, year_level, section_id FROM students WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return new Student(
						rs.getInt("id"),
						rs.getString("student_id"),
						rs.getString("name"),
						rs.getString("year_level"),
						rs.getInt("section_id")
					);
				}
			}
		}
		return null;
	}

	public void update(Student student) throws SQLException {
		String sql =
			"UPDATE students SET student_id = ?, name = ?, year_level = ?, section_id = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, student.getStudentId());
			pstmt.setString(2, student.getName());
			pstmt.setString(3, student.getYearLevel());
			if (student.getSectionId() > 0) {
				pstmt.setInt(4, student.getSectionId());
			} else {
				pstmt.setNull(4, Types.INTEGER);
			}
			pstmt.setInt(5, student.getId());
			pstmt.executeUpdate();
		}
	}
}
