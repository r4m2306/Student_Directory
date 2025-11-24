package scheduler.model;

public class User {

	private int id;
	private String name;
	private String role;
	private String department;
	private String email;

	public User() {}

	public User(int id, String name, String role, String department, String email) {
		this.id = id;
		this.name = name;
		this.role = role;
		this.department = department;
		this.email = email;
	}

	public User(String name, String role, String department, String email) {
		this.name = name;
		this.role = role;
		this.department = department;
		this.email = email;
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getRole() {
		return role;
	}

	public void setRole(String role) {
		this.role = role;
	}

	public String getDepartment() {
		return department;
	}

	public void setDepartment(String department) {
		this.department = department;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	@Override
	public String toString() {
		return name + " (" + role + ")";
	}
}
