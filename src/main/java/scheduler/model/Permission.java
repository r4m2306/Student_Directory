package scheduler.model;

/**
 * Represents a permission that can be granted to users or roles.
 * Permissions control access to specific actions within the application.
 */
public class Permission {

	private int id;
	private String code;
	private String name;
	private String description;
	private String category;

	public Permission() {}

	public Permission(int id, String code, String name, String description, String category) {
		this.id = id;
		this.code = code;
		this.name = name;
		this.description = description;
		this.category = category;
	}

	public Permission(String code, String name, String description, String category) {
		this(0, code, name, description, category);
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	@Override
	public String toString() {
		return name;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) return true;
		if (obj == null || getClass() != obj.getClass()) return false;
		Permission that = (Permission) obj;
		return code != null && code.equals(that.code);
	}

	@Override
	public int hashCode() {
		return code != null ? code.hashCode() : 0;
	}
}
