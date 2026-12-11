package com.example.student.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限与数据范围回归测试（F-1 / F-2 / F-3 / F-5，对应 AC-B1 / AC-B2）：
 * - F-1：学生、教师均不能创建 / 修改全校基础数据（学生 / 班级 / 课程 / 教师）→ 403；管理员可。
 * - F-2：学生档案明细 / 班级名单 / 学生下拉按数据范围收敛（本人 / 所辖）→ 越权 403。
 * - F-3：成绩「修改」不得改挂到他人课程 → 403。
 * - F-5：班级详情 / 列表的 studentCount 等于真实人数。
 */
class PermissionScopeIntegrationTest extends AbstractApiTest {

    private Long foreignTeacherId;
    private Long foreignCourseId;
    private String foreignTeacherToken;

    @BeforeEach
    void setUp() throws Exception {
        seedBase();
        foreignTeacherId = insertTeacher("T002", "李老师");
        foreignCourseId = insertCourse("FOREIGN1", "他课", foreignTeacherId, 0, null);
        insertUser("teacher02", "Teacher@12345", "李老师", "TEACHER", foreignTeacherId, null);
        foreignTeacherToken = login("teacher02", "Teacher@12345");
    }

    // ---------------------------------------------------------------- F-1（8 个写接口）

    @Test
    void studentCannotCreateOrUpdateStudent() throws Exception {
        assertEquals(403, code(postJson("/api/students", studentToken,
                Map.of("studentNo", "S9P001", "name", "越权新增", "gender", 1))));
        assertEquals(403, code(putJson("/api/students/" + student2Id, studentToken,
                Map.of("studentNo", "20240002", "name", "越权改名", "gender", 2))));
    }

    @Test
    void studentCannotCreateOrUpdateClazz() throws Exception {
        assertEquals(403, code(postJson("/api/classes", studentToken,
                Map.of("classNo", "CN9", "className", "越权班级", "major", "计算机", "grade", 2024))));
        assertEquals(403, code(putJson("/api/classes/" + clazzId, studentToken,
                Map.of("classNo", "C001", "className", "越权改名", "major", "计算机", "grade", 2024))));
    }

    @Test
    void studentCannotCreateOrUpdateCourse() throws Exception {
        assertEquals(403, code(postJson("/api/courses", studentToken,
                Map.of("courseNo", "CX9", "courseName", "越权课程", "credit", 3.0, "hours", 48,
                        "semester", "2024-2025-1", "courseType", 2))));
        assertEquals(403, code(putJson("/api/courses/" + courseId, studentToken,
                Map.of("courseNo", "CS101", "courseName", "越权改名", "credit", 3.0, "hours", 48,
                        "semester", "2024-2025-1", "courseType", 2))));
    }

    @Test
    void studentCannotCreateOrUpdateTeacher() throws Exception {
        assertEquals(403, code(postJson("/api/teachers", studentToken,
                Map.of("teacherNo", "TX9", "name", "越权教师", "gender", 1))));
        assertEquals(403, code(putJson("/api/teachers/" + teacherId, studentToken,
                Map.of("teacherNo", "T001", "name", "越权改名", "gender", 1))));
    }

    @Test
    void plainTeacherCannotMaintainBaseDataButAdminCan() throws Exception {
        // 教师同样不得维护基础数据（仅 ADMIN）
        assertEquals(403, code(postJson("/api/students", teacherToken,
                Map.of("studentNo", "S9T001", "name", "教师越权", "gender", 1))));
        assertEquals(403, code(postJson("/api/courses", teacherToken,
                Map.of("courseNo", "CX8", "courseName", "教师越权", "credit", 3.0, "hours", 48,
                        "semester", "2024-2025-1", "courseType", 2))));
        assertEquals(403, code(postJson("/api/teachers", teacherToken,
                Map.of("teacherNo", "TX8", "name", "教师越权", "gender", 1))));
        assertEquals(403, code(postJson("/api/classes", teacherToken,
                Map.of("classNo", "CN8", "className", "教师越权", "major", "计算机", "grade", 2024))));

        // 管理员仍可正常写入（避免角色门过宽）
        assertEquals(0, code(postJson("/api/courses", adminToken,
                Map.of("courseNo", "CADM1", "courseName", "管理员课程", "credit", 3.0, "hours", 48,
                        "semester", "2024-2025-1", "courseType", 2))));
        assertEquals(0, code(putJson("/api/students/" + studentId, adminToken,
                Map.of("studentNo", "20240001", "name", "王浩然", "gender", 1))));
    }

    // ---------------------------------------------------------------- F-2（明细 / 名单 / 选项）

    @Test
    void studentCannotReadOthersDetailButCanReadOwn() throws Exception {
        assertEquals(403, code(exchange("/api/students/" + student2Id, HttpMethod.GET, studentToken)));
        JsonNode me = data(exchange("/api/students/me", HttpMethod.GET, studentToken));
        assertEquals("20240001", me.get("studentNo").asText());
    }

    @Test
    void studentCannotEnumerateOptionsOrClassRoster() throws Exception {
        assertEquals(403, code(exchange("/api/students/options", HttpMethod.GET, studentToken)));
        assertEquals(403, code(exchange("/api/classes/" + clazzId + "/students", HttpMethod.GET, studentToken)));
    }

    @Test
    void teacherCannotReadStudentsOutsideOwnScope() throws Exception {
        // 无关教师（非班主任、无所授课程）读他人档案 / 班内名单 → 403
        assertEquals(403, code(exchange("/api/students/" + studentId, HttpMethod.GET, foreignTeacherToken)));
        assertEquals(403, code(exchange("/api/classes/" + clazzId + "/students", HttpMethod.GET, foreignTeacherToken)));
        // 无关教师的可选学生下拉为空集（范围收敛，不泄露）
        assertEquals(0, code(exchange("/api/students/options", HttpMethod.GET, foreignTeacherToken)));
        assertEquals(0, data(exchange("/api/students/options", HttpMethod.GET, foreignTeacherToken)).size());
    }

    @Test
    void headTeacherCanReadOwnScope() throws Exception {
        // 班主任（teacher01）可读所辖班级名单与所辖学生档案
        JsonNode roster = data(exchange("/api/classes/" + clazzId + "/students", HttpMethod.GET, teacherToken));
        assertEquals(2, roster.size());

        assertEquals(0, code(exchange("/api/students/" + studentId, HttpMethod.GET, teacherToken)));
        JsonNode options = data(exchange("/api/students/options", HttpMethod.GET, teacherToken));
        assertTrue(options.size() >= 1);
        boolean containsOwn = false;
        for (JsonNode item : options) {
            if (item.get("id").asLong() == studentId) {
                containsOwn = true;
            }
        }
        assertTrue(containsOwn, "班主任下拉应包含所辖学生");
    }

    // ---------------------------------------------------------------- F-3（成绩改课越权）

    @Test
    void teacherCannotReassignScoreToForeignCourse() throws Exception {
        ResponseEntity<String> created = postJson("/api/scores", teacherToken,
                Map.of("studentId", studentId, "courseId", courseId, "score", 70,
                        "examTerm", "2024-2025-1"));
        assertEquals(0, code(created));
        long scoreId = data(created).get("id").asLong();

        // 新增路径守卫（对照）
        assertEquals(403, code(postJson("/api/scores", teacherToken,
                Map.of("studentId", studentId, "courseId", foreignCourseId, "score", 80,
                        "examTerm", "2024-2025-1"))));

        // 修改路径：把成绩改挂到他人课程 → 403，且原记录课程未被改写
        assertEquals(403, code(putJson("/api/scores/" + scoreId, teacherToken,
                Map.of("studentId", studentId, "courseId", foreignCourseId, "score", 99,
                        "examTerm", "2024-2025-1"))));
        assertEquals(courseId, data(exchange("/api/scores?courseId=" + courseId, HttpMethod.GET, teacherToken))
                .get("records").get(0).get("courseId").asLong());
    }

    // ---------------------------------------------------------------- F-5（班级人数口径）

    @Test
    void classStudentCountMatchesActualStudents() throws Exception {
        JsonNode detail = data(exchange("/api/classes/" + clazzId, HttpMethod.GET, adminToken));
        assertEquals(2, detail.get("studentCount").asLong());

        JsonNode page = data(exchange("/api/classes", HttpMethod.GET, adminToken));
        assertFalse(page.get("records").isEmpty());
        assertEquals(2, page.get("records").get(0).get("studentCount").asLong());
    }
}
