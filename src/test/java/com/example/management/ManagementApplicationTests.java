package com.example.management;

import com.example.management.auth.User;
import com.example.management.auth.UserRepository;
import com.example.management.student.StudentRepository;
import com.example.management.teacher.TeacherRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ManagementApplicationTests {
    @Autowired
    private MockMvc mvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private UserRepository users;

    @Autowired
    private StudentRepository students;

    @Autowired
    private TeacherRepository teachers;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.auth.username}")
    private String adminUsername;

    @Value("${app.auth.password}")
    private String adminPassword;

    @Test
    void doesNotSeedSampleStudentsOrTeachers() {
        assertThat(students.count()).isZero();
        assertThat(teachers.count()).isZero();
    }

    @BeforeEach
    void createAdminForTests() {
        if (!users.existsByUsername(adminUsername)) {
            users.save(new User(adminUsername, null, passwordEncoder.encode(adminPassword), "ADMIN"));
        }
    }

    @Test
    void controllerExceptionsUseConsistentJsonErrorResponse() throws Exception {
        String adminToken = login(adminUsername, adminPassword);
        mvc.perform(post("/api/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Student name is required"))
                .andExpect(jsonPath("$.path").value("/api/students"))
                .andExpect(jsonPath("$.timestamp").exists());

        mvc.perform(get("/api/student/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Student with ID " + Long.MAX_VALUE + " was not found"));

        mvc.perform(post("/api/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Request body is missing or contains invalid JSON"));
    }

    @Test
    void studentRecordsAreViewableByEveryoneButWritableOnlyByAdmins() throws Exception {
        String adminToken = login(adminUsername, adminPassword);
        String studentBody = """
                {"name":"Admin Test Student","email":"admin.student@example.com", "phone":"+1 555 0101", "grade":"Grade 8", "dateOfBirth":"2012-04-15"}
                """;
        String studentResponse = mvc.perform(post("/api/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(studentBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Admin Test Student"))
                .andExpect(jsonPath("$.phone").value("+1 555 0101"))
                .andExpect(jsonPath("$.grade").value("Grade 8"))
                .andExpect(jsonPath("$.dateOfBirth").value("2012-04-15"))
                .andReturn().getResponse().getContentAsString();
        long studentId = objectMapper.readTree(studentResponse).get("id").asLong();

        mvc.perform(get("/api/students")).andExpect(status().isOk());
        mvc.perform(get("/api/student/{id}", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value(nullValue()))
                .andExpect(jsonPath("$.dateOfBirth").value(nullValue()));
        mvc.perform(get("/api/student/{id}", studentId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("+1 555 0101"))
                .andExpect(jsonPath("$.dateOfBirth").value("2012-04-15"));
        mvc.perform(post("/api/students").contentType(MediaType.APPLICATION_JSON).content(studentBody))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/student/{id}", studentId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated Admin Student\","
                                + "\"email\":\"admin.student@example.com\","
                                + "\"phone\":\"+1 555 0102\",\"grade\":\"Grade 9\","
                                + "\"dateOfBirth\":\"2012-04-15\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Admin Student"))
                .andExpect(jsonPath("$.phone").value("+1 555 0102"))
                .andExpect(jsonPath("$.grade").value("Grade 9"))
                .andExpect(jsonPath("$.dateOfBirth").value("2012-04-15"));

        mvc.perform(get("/api/teachers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/teachers"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());

        String username = "test-" + System.nanoTime();
        RegisterPayload registrationPayload = new RegisterPayload(
                username,
                "test-" + System.nanoTime() + "@example.com",
                "correct-horse-battery");
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registrationPayload)))
                .andExpect(status().isUnauthorized());
        String registration = mvc.perform(post("/api/auth/register")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registrationPayload)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(registration).get("token").asText();
        assertThat(users.findByUsername(username).orElseThrow().getPassword()).startsWith("$2");
        assertThat(users.findByUsername(username).orElseThrow().getRole()).isEqualTo("USER");
        mvc.perform(post("/api/auth/register").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registrationPayload)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterPayload(
                                "forbidden-" + System.nanoTime(), null, "valid-password"))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/students").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(studentBody))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/student/{id}", studentId).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Forbidden Update\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/student/{id}", studentId).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/student/{id}", studentId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/student/{id}", studentId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/student/{id}", studentId)).andExpect(status().isNotFound());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username
                                + "\",\"password\":\"incorrect-password\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username
                                + "\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
        mvc.perform(get("/api/teachers").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());

        String teacherBody = "{\"name\":\"JWT Teacher\","
                + "\"email\":\"jwt.teacher@example.com\",\"subject\":\"Security\","
                + "\"phone\":\"+1 555 0201\",\"department\":\"Science\","
                + "\"qualification\":\"M.Ed.\"}";
        String teacherResponse = mvc.perform(post("/api/teachers").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(teacherBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phone").value("+1 555 0201"))
                .andExpect(jsonPath("$.department").value("Science"))
                .andExpect(jsonPath("$.qualification").value("M.Ed."))
                .andReturn().getResponse().getContentAsString();
        long teacherId = objectMapper.readTree(teacherResponse).get("id").asLong();
        mvc.perform(get("/api/teacher/{id}", teacherId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(put("/api/teacher/{id}", teacherId).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"JWT Teacher Updated\","
                                + "\"email\":\"jwt.teacher@example.com\",\"subject\":\"API Security\","
                                + "\"phone\":\"+1 555 0202\",\"department\":\"Technology\","
                                + "\"qualification\":\"Ph.D.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("API Security"))
                .andExpect(jsonPath("$.phone").value("+1 555 0202"))
                .andExpect(jsonPath("$.department").value("Technology"))
                .andExpect(jsonPath("$.qualification").value("Ph.D."));
        mvc.perform(delete("/api/teacher/{id}", teacherId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/teachers").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String login(String username, String password) throws Exception {
        String response = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(username, password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("token").asText();
    }

    private record LoginPayload(String username, String password) {
    }

    private record RegisterPayload(String username, String email, String password) {
    }
}
