package scheduler.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.Base64;
import scheduler.dao.UserDAO;
import scheduler.model.User;

/**
 * Service for authentication operations.
 */
public class AuthService {

	private final UserDAO userDAO = new UserDAO();

	/**
	 * Attempts to authenticate a user with the given credentials.
	 * 
	 * @param username the username
	 * @param password the plain text password
	 * @return the authenticated User if successful, null otherwise
	 */
	public User authenticate(String username, String password) {
		if (username == null || username.isBlank() || password == null || password.isBlank()) {
			return null;
		}

		try {
			User user = userDAO.findByUsername(username);
			if (user == null) {
				return null;
			}

			if (!user.isActive()) {
				return null;
			}

			String passwordHash = hashPassword(password);
			if (passwordHash.equals(user.getPasswordHash())) {
				return user;
			}
		} catch (SQLException e) {
			System.err.println("Authentication error: " + e.getMessage());
		}

		return null;
	}

	/**
	 * Changes the password for a user.
	 * 
	 * @param userId the user ID
	 * @param oldPassword the current password
	 * @param newPassword the new password
	 * @return true if password was changed successfully
	 */
	public boolean changePassword(int userId, String oldPassword, String newPassword) {
		try {
			User user = userDAO.findById(userId);
			if (user == null) {
				return false;
			}

			String oldHash = hashPassword(oldPassword);
			if (!oldHash.equals(user.getPasswordHash())) {
				return false;
			}

			String newHash = hashPassword(newPassword);
			userDAO.updatePassword(userId, newHash);
			return true;
		} catch (SQLException e) {
			System.err.println("Password change error: " + e.getMessage());
			return false;
		}
	}

	/**
	 * Hashes a password using SHA-256.
	 * 
	 * @param password the plain text password
	 * @return the base64-encoded hash
	 */
	public static String hashPassword(String password) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(hash);
		} catch (NoSuchAlgorithmException e) {
			throw new RuntimeException("SHA-256 not available", e);
		}
	}
}
