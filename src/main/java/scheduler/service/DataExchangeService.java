package scheduler.service;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import scheduler.dao.ClassroomDAO;
import scheduler.dao.CourseDAO;
import scheduler.dao.PermissionDAO;
import scheduler.dao.RoleDAO;
import scheduler.dao.SectionDAO;
import scheduler.dao.StudentDAO;
import scheduler.dao.UserDAO;
import scheduler.model.Classroom;
import scheduler.model.Course;
import scheduler.model.Permission;
import scheduler.model.Role;
import scheduler.model.Section;
import scheduler.model.Student;
import scheduler.model.User;
import scheduler.util.JsonUtils;

public class DataExchangeService {

    private final ClassroomDAO classroomDAO = new ClassroomDAO();
    private final CourseDAO courseDAO = new CourseDAO();
    private final SectionDAO sectionDAO = new SectionDAO();
    private final StudentDAO studentDAO = new StudentDAO();
    private final UserDAO userDAO = new UserDAO();
    private final RoleDAO roleDAO = new RoleDAO();
    private final PermissionDAO permissionDAO = new PermissionDAO();

    public void exportCourses(File file, List<Course> courses) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Course c : courses) {
            list.add(c.toMap());
        }
        String json = JsonUtils.serialize(list);
        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    public void importCourses(File file) throws IOException, SQLException {
        String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        Object parsed = JsonUtils.parse(json);
        
        List<Object> list;
        if (parsed instanceof List) {
            list = (List<Object>) parsed;
        } else if (parsed instanceof Map) {
            list = List.of(parsed);
        } else {
            throw new IOException("Invalid JSON format");
        }

        for (Object obj : list) {
            if (obj instanceof Map) {
                Course course = Course.fromMap((Map<String, Object>) obj);
                // Resolve instructor
                if (course.getInstructor() == null && ((Map) obj).containsKey("instructor")) {
                    String username = (String) ((Map) obj).get("instructor");
                    User instructor = userDAO.findByUsername(username);
                    course.setInstructor(instructor);
                }
                courseDAO.insert(course);
            }
        }
    }

    public void exportSections(File file, List<Section> sections) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Section s : sections) {
            list.add(s.toMap());
        }
        String json = JsonUtils.serialize(list);
        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    public void importSections(File file) throws IOException, SQLException {
        String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        Object parsed = JsonUtils.parse(json);
        
        List<Object> list;
        if (parsed instanceof List) {
            list = (List<Object>) parsed;
        } else if (parsed instanceof Map) {
            list = List.of(parsed);
        } else {
            throw new IOException("Invalid JSON format");
        }

        for (Object obj : list) {
            if (obj instanceof Map) {
                Section section = Section.fromMap((Map<String, Object>) obj);
                sectionDAO.insert(section);
            }
        }
    }

    public void exportStudents(File file, List<Student> students) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Student s : students) {
            list.add(s.toMap());
        }
        String json = JsonUtils.serialize(list);
        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    public void importStudents(File file) throws IOException, SQLException {
        String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        Object parsed = JsonUtils.parse(json);
        
        List<Object> list;
        if (parsed instanceof List) {
            list = (List<Object>) parsed;
        } else if (parsed instanceof Map) {
            list = List.of(parsed);
        } else {
            throw new IOException("Invalid JSON format");
        }

        for (Object obj : list) {
            if (obj instanceof Map) {
                Student student = Student.fromMap((Map<String, Object>) obj);
                // Resolve section
                if (student.getSectionName() != null) {
                    Section section = sectionDAO.findByName(student.getSectionName());
                    if (section != null) {
                        student.setSectionId(section.getId());
                    }
                }
                studentDAO.insert(student);
            }
        }
    }

    public void exportClassrooms(File file, List<Classroom> classrooms) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Classroom c : classrooms) {
            list.add(c.toMap());
        }
        String json = JsonUtils.serialize(list);
        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    public void importClassrooms(File file) throws IOException, SQLException {
        String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        Object parsed = JsonUtils.parse(json);
        
        List<Object> list;
        if (parsed instanceof List) {
            list = (List<Object>) parsed;
        } else if (parsed instanceof Map) {
            list = List.of(parsed);
        } else {
            throw new IOException("Invalid JSON format");
        }

        for (Object obj : list) {
            if (obj instanceof Map) {
                Classroom classroom = Classroom.fromMap((Map<String, Object>) obj);
                classroomDAO.insert(classroom);
            }
        }
    }

    public void exportUsers(File file, List<User> users) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (User u : users) {
            list.add(u.toMap());
        }
        String json = JsonUtils.serialize(list);
        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    public void importUsers(File file) throws IOException, SQLException {
        String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        Object parsed = JsonUtils.parse(json);
        
        List<Object> list;
        if (parsed instanceof List) {
            list = (List<Object>) parsed;
        } else if (parsed instanceof Map) {
            list = List.of(parsed);
        } else {
            throw new IOException("Invalid JSON format");
        }

        for (Object obj : list) {
            if (obj instanceof Map) {
                Map<String, Object> map = (Map<String, Object>) obj;
                User user = User.fromMap(map);
                
                // Resolve Role
                if (map.containsKey("role")) {
                    String roleName = (String) map.get("role");
                    Role role = roleDAO.findByName(roleName);
                    if (role != null) {
                        user.setRole(role);
                    }
                }

                // Resolve Direct Permissions
                if (map.containsKey("directPermissions")) {
                    List<String> permCodes = (List<String>) map.get("directPermissions");
                    List<Permission> permissions = new ArrayList<>();
                    for (String code : permCodes) {
                        Permission p = permissionDAO.findByCode(code);
                        if (p != null) {
                            permissions.add(p);
                        }
                    }
                    user.setDirectPermissions(permissions);
                }

                userDAO.insert(user);
            }
        }
    }

    public void exportRoles(File file, List<Role> roles) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Role r : roles) {
            list.add(r.toMap());
        }
        String json = JsonUtils.serialize(list);
        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    public void importRoles(File file) throws IOException, SQLException {
        String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        Object parsed = JsonUtils.parse(json);
        
        List<Object> list;
        if (parsed instanceof List) {
            list = (List<Object>) parsed;
        } else if (parsed instanceof Map) {
            list = List.of(parsed);
        } else {
            throw new IOException("Invalid JSON format");
        }

        for (Object obj : list) {
            if (obj instanceof Map) {
                Map<String, Object> map = (Map<String, Object>) obj;
                Role role = Role.fromMap(map);

                // Resolve Permissions
                if (map.containsKey("permissions")) {
                    List<String> permCodes = (List<String>) map.get("permissions");
                    List<Permission> permissions = new ArrayList<>();
                    for (String code : permCodes) {
                        Permission p = permissionDAO.findByCode(code);
                        if (p != null) {
                            permissions.add(p);
                        }
                    }
                    role.setPermissions(permissions);
                }

                roleDAO.insert(role);
            }
        }
    }
}
