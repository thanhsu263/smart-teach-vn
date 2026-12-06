package com.smartteach.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class DashboardIntegrationTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void newTeacherSeesZeros() throws Exception {
        String teacher = signUpTeacher();

        perform(teacher, get("/api/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classCount").value(0))
                .andExpect(jsonPath("$.studentCount").value(0))
                .andExpect(jsonPath("$.openAssignmentCount").value(0))
                .andExpect(jsonPath("$.pendingReviewCount").value(0));
    }

    @Test
    void countsOnlyTheTeachersOwnData() throws Exception {
        String teacher = signUpTeacher();
        long classA = createClass(teacher, "10A1");
        long classB = createClass(teacher, "10A2");
        List<Long> students = addStudents(teacher, classA, "An", "Bình", "Chi");
        addStudents(teacher, classB, "Dũng");

        long open = insertAssignment(classA, "'published'", "NULL", "now() + interval '1 day'", "NULL");
        insertAssignment(classA, "'published'", "NULL", "NULL", "NULL");
        insertAssignment(classA, "'draft'", "NULL", "NULL", "NULL");
        insertAssignment(classA, "'closed'", "NULL", "NULL", "now()");
        insertAssignment(classA, "'published'", "now() - interval '2 days'", "now() - interval '1 day'", "NULL");
        insertAssignment(classA, "'published'", "now() + interval '1 day'", "NULL", "NULL");
        insertAttempt(open, students.get(0), "pending_review");
        insertAttempt(open, students.get(1), "pending_review");
        insertAttempt(open, students.get(2), "submitted");

        // Another teacher's class, students, open assignment and essay waiting for review.
        String other = signUpTeacher();
        long otherClass = createClass(other, "12C");
        List<Long> otherStudents = addStudents(other, otherClass, "Giang", "Hà");
        long otherOpen = insertAssignment(otherClass, "'published'", "NULL", "NULL", "NULL");
        insertAttempt(otherOpen, otherStudents.get(0), "pending_review");

        perform(teacher, get("/api/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classCount").value(2))
                .andExpect(jsonPath("$.studentCount").value(4))
                .andExpect(jsonPath("$.openAssignmentCount").value(2))
                .andExpect(jsonPath("$.pendingReviewCount").value(2));
        perform(other, get("/api/dashboard/summary"))
                .andExpect(jsonPath("$.classCount").value(1))
                .andExpect(jsonPath("$.studentCount").value(2))
                .andExpect(jsonPath("$.openAssignmentCount").value(1))
                .andExpect(jsonPath("$.pendingReviewCount").value(1));
    }

    @Test
    void needsSignIn() throws Exception {
        mvc.perform(get("/api/dashboard/summary")).andExpect(status().isUnauthorized());
    }

    private long createClass(String auth, String name) throws Exception {
        String json = perform(auth, post("/api/classes"), "{\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private List<Long> addStudents(String auth, long classId, String... names) throws Exception {
        String body = "{\"names\":[" + String.join(",", List.of(names).stream().map(n -> "\"" + n + "\"").toList()) + "]}";
        String json = perform(auth, post("/api/classes/" + classId + "/students"), body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Number> ids = JsonPath.read(json, "$[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    /** Schedule values are SQL expressions, so they are relative to the database clock. */
    private long insertAssignment(long classId, String status, String opensAt, String dueAt, String closedAt) {
        Long ownerId = jdbc.queryForObject("SELECT owner_id FROM classes WHERE id = ?", Long.class, classId);
        String code = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        String snapshot = status.equals("'draft'") ? "NULL" : "'{}'::jsonb";
        return jdbc.queryForObject("""
                INSERT INTO assignments (owner_id, class_id, title, public_code, status, quiz_snapshot,
                                         opens_at, due_at, closed_at)
                VALUES (?, ?, 'Bài', ?, %s, %s, %s, %s, %s) RETURNING id"""
                .formatted(status, snapshot, opensAt, dueAt, closedAt), Long.class, ownerId, classId, code);
    }

    private void insertAttempt(long assignmentId, long studentId, String status) {
        jdbc.update("INSERT INTO attempts (assignment_id, student_id, status, submitted_at) VALUES (?, ?, ?, now())",
                assignmentId, studentId, status);
    }
}
