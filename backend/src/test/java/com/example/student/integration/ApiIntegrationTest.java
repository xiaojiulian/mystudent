package com.example.student.integration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.entity.Student;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端到端集成测试（H2 MySQL 兼容模式 + 内存 Redis 替身）：
 * AC-B1（三角色登录 / 401）、AC-B2（越权 403）、AC-B4（学号唯一 + 删除后复用）、
 * AC-B6（成绩范围 + 留痕）、AC-B8（看板与统计口径）、AC-B12（公告已读）、AC-B13（分页钳制）。
 */
class ApiIntegrationTest extends AbstractApiTest {

    @BeforeEach
    void setUp() throws Exception {
        seedBase();
    }

    // ---------------------------------------------------------------- AC-B1

    @Test
    void threeRolesLoginWithDistinctRolesAndRejectUnknownCredentials() throws Exception {
        JsonNode admin = data(exchange("/api/auth/me", HttpMethod.GET, adminToken));
        JsonNode teacher = data(exchange("/api/auth/me", HttpMethod.GET, teacherToken));
        JsonNode student = data(exchange("/api/auth/me", HttpMethod.GET, studentToken));
        assertEquals("ADMIN", admin.get("role").asText());
        assertEquals("TEACHER", teacher.get("role").asText());
        assertEquals("STUDENT", student.get("role").asText());
        assertEquals(teacherId, teacher.get("refId").asLong());
        assertEquals(studentId, student.get("refId").asLong());

        // 错误口令 -> 401
        ResponseEntity<String> bad = postJson("/api/auth/login", adminToken,
                Map.of("username", ADMIN, "password", "wrong",
                        "captchaId", "c-1", "captchaCode", "ABCD"));
        assertEquals(401, code(bad));

        // 无令牌 -> HTTP 401
        ResponseEntity<String> anonymous = rest.getForEntity("/api/students", String.class);
        assertEquals(401, anonymous.getStatusCode().value());
        assertEquals(401, code(anonymous));

        // 登出后同令牌 -> 401（黑名单生效）
        rest.exchange("/api/auth/logout", HttpMethod.POST, new org.springframework.http.HttpEntity<>(bearer(teacherToken)), String.class);
        assertEquals(401, exchange("/api/auth/me", HttpMethod.GET, teacherToken).getStatusCode().value());
    }

    // ---------------------------------------------------------------- AC-B2

    @Test
    void studentCannotReadManagementListAndTeacherCannotDelete() throws Exception {
        ResponseEntity<String> list = exchange("/api/students", HttpMethod.GET, studentToken);
        assertEquals(200, list.getStatusCode().value());
        assertEquals(403, code(list));

        ResponseEntity<String> del = exchange("/api/students/" + studentId, HttpMethod.DELETE, teacherToken);
        assertEquals(403, code(del));

        JsonNode me = data(exchange("/api/students/me", HttpMethod.GET, studentToken));
        assertEquals("20240001", me.get("studentNo").asText());

        // 学生访问他人成绩 -> 403
        ResponseEntity<String> other = exchange("/api/scores/student/" + student2Id, HttpMethod.GET, studentToken);
        assertEquals(403, code(other));

        // 学生访问账号管理 -> 403
        assertEquals(403, code(exchange("/api/accounts", HttpMethod.GET, studentToken)));
    }

    // ---------------------------------------------------------------- AC-B4

    @Test
    void studentNoIsUniqueAndReusableAfterLogicalDelete() throws Exception {
        ResponseEntity<String> duplicate = postJson("/api/students", adminToken,
                Map.of("studentNo", "20240001", "name", "重复学号", "gender", 1));
        assertEquals(409, code(duplicate));
        assertEquals(1, studentMapper.selectCount(Wrappers.<Student>lambdaQuery()
                .eq(Student::getStudentNo, "20240001")));

        // 逻辑删除后，同学号可重新使用
        assertEquals(200, exchange("/api/students/" + studentId, HttpMethod.DELETE, adminToken).getStatusCode().value());
        ResponseEntity<String> recreated = postJson("/api/students", adminToken,
                Map.of("studentNo", "20240001", "name", "复学学生", "gender", 2));
        assertEquals(0, code(recreated));
        // 生效记录（deleted=0）1 条；表内共 2 行（历史保留，BR-6 / AC-B11）
        assertEquals(1, studentMapper.selectCount(Wrappers.<Student>lambdaQuery()
                .eq(Student::getStudentNo, "20240001")));
        assertEquals(3, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM student", Integer.class));
    }

    // ---------------------------------------------------------------- AC-B6

    @Test
    void scoreRangeIsValidatedAndUpdatesLeaveAuditTrail() throws Exception {
        ResponseEntity<String> outOfRange = postJson("/api/scores", teacherToken,
                Map.of("studentId", studentId, "courseId", courseId, "score", 101,
                        "examTerm", "2024-2025-1"));
        assertEquals(400, code(outOfRange));

        ResponseEntity<String> created = postJson("/api/scores", teacherToken,
                Map.of("studentId", studentId, "courseId", courseId, "score", 70,
                        "examTerm", "2024-2025-1"));
        assertEquals(0, code(created));
        long scoreId = data(created).get("id").asLong();

        ResponseEntity<String> updated = putJson("/api/scores/" + scoreId, teacherToken,
                Map.of("studentId", studentId, "courseId", courseId, "score", 88,
                        "examTerm", "2024-2025-1"));
        assertEquals(0, code(updated));

        JsonNode logs = data(exchange("/api/scores/" + scoreId + "/logs", HttpMethod.GET, teacherToken));
        assertEquals(1, logs.size());
        assertEquals(70, logs.get(0).get("beforeValue").asInt());
        assertEquals(88, logs.get(0).get("afterValue").asInt());
        assertEquals("张老师", logs.get(0).get("operatorName").asText());
        assertNotNull(logs.get(0).get("createdAt").asText());
    }

    // ---------------------------------------------------------------- AC-B8

    @Test
    void dashboardAndStatsMatchDetailData() throws Exception {
        postJson("/api/scores", adminToken, Map.of("studentId", studentId, "courseId", courseId,
                "score", 90, "examTerm", "2024-2025-1"));

        JsonNode overview = data(exchange("/api/dashboard/overview", HttpMethod.GET, adminToken));
        assertEquals(2, overview.get("studentCount").asLong());
        assertEquals(1, overview.get("clazzCount").asLong());
        assertEquals(1, overview.get("courseCount").asLong());
        assertEquals("SCHOOL", overview.get("scope").asText());

        JsonNode stats = data(exchange("/api/scores/stats?courseId=" + courseId, HttpMethod.GET, adminToken));
        assertEquals(1, stats.get("total").asLong());
        // 精确小数位由 ScoreCalcTest 断言；此处校验口径一致（均由 score 明细重算）
        assertEquals(90.0, stats.get("average").asDouble(), 0.001);
        assertEquals(100.0, stats.get("passRate").asDouble(), 0.001);
        JsonNode ranking = stats.get("ranking");
        assertEquals(1, ranking.size());
        assertEquals(1, ranking.get(0).get("rank").asInt());
        assertEquals("王浩然", ranking.get(0).get("studentName").asText());

        // 学生看板只看本人范围
        JsonNode studentOverview = data(exchange("/api/dashboard/overview", HttpMethod.GET, studentToken));
        assertEquals("STUDENT", studentOverview.get("scope").asText());
        assertEquals(1, studentOverview.get("studentCount").asLong());
    }

    // ---------------------------------------------------------------- AC-B12

    @Test
    void announcementReadStateIsTracked() throws Exception {
        ResponseEntity<String> created = postJson("/api/announcements", adminToken,
                Map.of("title", "开学通知", "content", "请于 9 月 1 日报到"));
        long id = data(created).get("id").asLong();

        JsonNode before = data(exchange("/api/announcements/" + id, HttpMethod.GET, studentToken));
        assertEquals(false, before.get("read").asBoolean());
        assertEquals(0, before.get("readCount").asLong());

        rest.exchange("/api/announcements/" + id + "/read", HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(bearer(studentToken)), String.class);

        JsonNode after = data(exchange("/api/announcements/" + id, HttpMethod.GET, studentToken));
        assertEquals(true, after.get("read").asBoolean());
        JsonNode reads = data(exchange("/api/announcements/" + id + "/reads", HttpMethod.GET, adminToken));
        assertEquals(1, reads.get("readCount").asLong());
    }

    // ---------------------------------------------------------------- AC-B13

    @Test
    void paginationDefaultsToTenAndClampsToHundred() throws Exception {
        JsonNode page = data(exchange("/api/students?size=200", HttpMethod.GET, adminToken));
        assertEquals(100, page.get("size").asLong());
        assertEquals(1, page.get("page").asLong());
        assertTrue(page.get("records").isArray());

        JsonNode defaults = data(exchange("/api/students", HttpMethod.GET, adminToken));
        assertEquals(10, defaults.get("size").asLong());
    }
}
