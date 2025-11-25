package scheduler.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import scheduler.db.DatabaseManager;
import scheduler.model.Section;

public class SectionDAO {

	public void insert(Section section) throws SQLException {
		String sql = "INSERT INTO sections(name, year_level) VALUES(?, ?)";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, section.getName());
			pstmt.setString(2, section.getYearLevel());
			pstmt.executeUpdate();
		}
	}

	public List<Section> findAll() throws SQLException {
		String sql = "SELECT id, name, year_level FROM sections";
		List<Section> list = new ArrayList<>();

		try (
			Connection conn = DatabaseManager.connect();
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql)
		) {
			while (rs.next()) {
				list.add(
					new Section(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getString("year_level")
					)
				);
			}
		}
		return list;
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
		String sql = "SELECT id, name, year_level FROM sections WHERE id = ?";
		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setInt(1, id);
			try (ResultSet rs = pstmt.executeQuery()) {
				if (rs.next()) {
					return new Section(
						rs.getInt("id"),
						rs.getString("name"),
						rs.getString("year_level")
					);
				}
			}
		}
		return null;
	}

	public void update(Section section) throws SQLException {
		String sql =
			"UPDATE sections SET name = ?, year_level = ? WHERE id = ?";

		try (
			Connection conn = DatabaseManager.connect();
			PreparedStatement pstmt = conn.prepareStatement(sql)
		) {
			pstmt.setString(1, section.getName());
			pstmt.setString(2, section.getYearLevel());
			pstmt.setInt(3, section.getId());
			pstmt.executeUpdate();
		}
	}
}
