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
import scheduler.util.CsvUtils;
import scheduler.util.DataFormat;
import scheduler.util.ExcelUtils;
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
        
        DataFormat format = DataFormat.fromFile(file);
        if (format == DataFormat.CSV) {
            String csv = CsvUtils.serialize(list);
            Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        } else if (format == DataFormat.EXCEL) {
            byte[] data = ExcelUtils.serialize(list);
            Files.write(file.toPath(), data);
        } else {
            String json = JsonUtils.serialize(list);
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        }
    }

    public void importCourses(File file) throws IOException, SQLException {
        List<Map<String, Object>> list = parseFile(file);

        for (Map<String, Object> map : list) {
            Course course = Course.fromMap(map);
            // Resolve instructor
            if (course.getInstructor() == null && map.containsKey("instructor")) {
                String username = (String) map.get("instructor");
                User instructor = userDAO.findByUsername(username);
                course.setInstructor(instructor);
            }
            courseDAO.insert(course);
        }
    }

    public void exportSections(File file, List<Section> sections) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Section s : sections) {
            list.add(s.toMap());
        }
        
        DataFormat format = DataFormat.fromFile(file);
        if (format == DataFormat.CSV) {
            String csv = CsvUtils.serialize(list);
            Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        } else if (format == DataFormat.EXCEL) {
            byte[] data = ExcelUtils.serialize(list);
            Files.write(file.toPath(), data);
        } else {
            String json = JsonUtils.serialize(list);
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        }
    }

    public void importSections(File file) throws IOException, SQLException {
        List<Map<String, Object>> list = parseFile(file);

        for (Map<String, Object> map : list) {
            Section section = Section.fromMap(map);
            sectionDAO.insert(section);
        }
    }

    public void exportStudents(File file, List<Student> students) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Student s : students) {
            list.add(s.toMap());
        }
        
        DataFormat format = DataFormat.fromFile(file);
        if (format == DataFormat.CSV) {
            String csv = CsvUtils.serialize(list);
            Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        } else if (format == DataFormat.EXCEL) {
            byte[] data = ExcelUtils.serialize(list);
            Files.write(file.toPath(), data);
        } else {
            String json = JsonUtils.serialize(list);
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        }
    }

    public void importStudents(File file) throws IOException, SQLException {
        List<Map<String, Object>> list = parseFile(file);

        for (Map<String, Object> map : list) {
            Student student = Student.fromMap(map);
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

    public void exportClassrooms(File file, List<Classroom> classrooms) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Classroom c : classrooms) {
            list.add(c.toMap());
        }
        
        DataFormat format = DataFormat.fromFile(file);
        if (format == DataFormat.CSV) {
            String csv = CsvUtils.serialize(list);
            Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        } else if (format == DataFormat.EXCEL) {
            byte[] data = ExcelUtils.serialize(list);
            Files.write(file.toPath(), data);
        } else {
            String json = JsonUtils.serialize(list);
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        }
    }

    public void importClassrooms(File file) throws IOException, SQLException {
        List<Map<String, Object>> list = parseFile(file);

        for (Map<String, Object> map : list) {
            Classroom classroom = Classroom.fromMap(map);
            classroomDAO.insert(classroom);
        }
    }

    public void exportUsers(File file, List<User> users) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (User u : users) {
            list.add(u.toMap());
        }
        
        DataFormat format = DataFormat.fromFile(file);
        if (format == DataFormat.CSV) {
            String csv = CsvUtils.serialize(list);
            Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        } else if (format == DataFormat.EXCEL) {
            byte[] data = ExcelUtils.serialize(list);
            Files.write(file.toPath(), data);
        } else {
            String json = JsonUtils.serialize(list);
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        }
    }

    public void importUsers(File file) throws IOException, SQLException {
        List<Map<String, Object>> list = parseFile(file);

        for (Map<String, Object> map : list) {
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
                // Note: CSV/Excel might store lists as comma-separated strings or JSON strings
                // For now, we assume simple structure or JSON string if complex
                Object permObj = map.get("directPermissions");
                List<String> permCodes = new ArrayList<>();
                if (permObj instanceof List) {
                    permCodes = (List<String>) permObj;
                } else if (permObj instanceof String) {
                    // Try to parse if it looks like a list
                    String s = (String) permObj;
                    if (s.startsWith("[") && s.endsWith("]")) {
                         // It's a JSON array string, let's try to parse it
                         Object parsed = JsonUtils.parse(s);
                         if (parsed instanceof List) {
                             permCodes = (List<String>) parsed;
                         }
                    } else {
                        // Maybe comma separated
                        String[] parts = s.split(",");
                        for(String p : parts) permCodes.add(p.trim());
                    }
                }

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

    public void exportRoles(File file, List<Role> roles) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Role r : roles) {
            list.add(r.toMap());
        }
        
        DataFormat format = DataFormat.fromFile(file);
        if (format == DataFormat.CSV) {
            String csv = CsvUtils.serialize(list);
            Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        } else if (format == DataFormat.EXCEL) {
            byte[] data = ExcelUtils.serialize(list);
            Files.write(file.toPath(), data);
        } else {
            String json = JsonUtils.serialize(list);
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        }
    }

    public void importRoles(File file) throws IOException, SQLException {
        List<Map<String, Object>> list = parseFile(file);

        for (Map<String, Object> map : list) {
            Role role = Role.fromMap(map);

            // Resolve Permissions
            if (map.containsKey("permissions")) {
                Object permObj = map.get("permissions");
                List<String> permCodes = new ArrayList<>();
                if (permObj instanceof List) {
                    permCodes = (List<String>) permObj;
                } else if (permObj instanceof String) {
                    String s = (String) permObj;
                    if (s.startsWith("[") && s.endsWith("]")) {
                         Object parsed = JsonUtils.parse(s);
                         if (parsed instanceof List) {
                             permCodes = (List<String>) parsed;
                         }
                    } else {
                        String[] parts = s.split(",");
                        for(String p : parts) permCodes.add(p.trim());
                    }
                }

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

    private List<Map<String, Object>> parseFile(File file) throws IOException {
        DataFormat format = DataFormat.fromFile(file);
        if (format == DataFormat.CSV) {
            String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            return CsvUtils.parse(content);
        } else if (format == DataFormat.EXCEL) {
            byte[] data = Files.readAllBytes(file.toPath());
            return ExcelUtils.parse(data);
        } else {
            String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            Object parsed = JsonUtils.parse(json);
            if (parsed instanceof List) {
                return (List<Map<String, Object>>) (List<?>) parsed;
            } else if (parsed instanceof Map) {
                return List.of((Map<String, Object>) parsed);
            } else {
                throw new IOException("Invalid JSON format");
            }
        }
    }
}
