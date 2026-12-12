package com.example.student.integration;

import com.example.student.support.InMemoryRedis;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 小程序端后端接口集成测试（真实 HTTP 链路，H2 + 内存 Redis 替身）。
 * <p>
 * 覆盖验收要点 1～6：风控锁定与到期、token 可用性、本人课表数据范围与时间段、
 * 未绑定档案 / 非学生拒绝、既有 Web 契约回归。
 */
class MiniAppIntegrationTest extends AbstractApiTest {

    private static final String MINI_LOGIN = "/api/auth/miniapp/login";
    private static final String MY_COURSES = "/api/miniapp/courses/mine";
    private static final String FAIL_KEY = "auth:miniapp:fail:student01";
    private static final String LOCK_KEY = "auth:miniapp:lock:student01";

    @BeforeEach
    void setUp() throws Exception {
        seedBase();
    }

    /** 匿名调用小程序登录（不携带 token）。 */
    private ResponseEntity<String> miniLogin(String username, String password) {
        return rest.postForEntity(MINI_LOGIN,
                new HttpEntity<>(Map.of("username", username, "password", password), jsonHeaders()),
                String.class);
    }

    private String miniLoginToken(String username, String password) throws Exception {
        ResponseEntity<String> response = miniLogin(username, password);
        assertEquals(0, code(response), "小程序登录未成功: " + response.getBody());
        return data(response).get("token").asText();
    }

    private String message(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody()).get("message").asText();
    }

    /** 让 student01 选一门带上课时间的课，返回课程 id。 */
    private Long enrollOwnCourse() throws Exception {
        Long course = insertCourse("CS102", "数据结构", teacherId, 40, null);
        insertSchedule(course, 1, 1, 2);
        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", course))));
        return course;
    }

    // ------------------------------------------------ 验收要点 1：连续失败 5 次后锁定

    @Test
    void locksAfterFiveFailuresAndRejectsSixth() throws Exception {
        for (int attempt = 1; attempt <= 5; attempt++) {
            assertEquals(401, code(miniLogin(STUDENT, "Wrong@12345")),
                    "第 " + attempt + " 次失败应返回 401");
        }
        assertTrue(Boolean.TRUE.equals(redisTemplate.hasKey(FAIL_KEY)), "应已写入失败计数");
        assertTrue(Boolean.TRUE.equals(redisTemplate.hasKey(LOCK_KEY)), "第 5 次失败应写入锁定标记");

        ResponseEntity<String> sixth = miniLogin(STUDENT, "Wrong@12345");
        assertEquals(429, code(sixth));
        assertTrue(message(sixth).contains("已锁定"), message(sixth));
        assertTrue(message(sixth).matches(".*请 \\d+ 分钟后重试"), message(sixth));
    }

    @Test
    void lockIsPerAccountAndDoesNotAffectOtherUsers() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            miniLogin(STUDENT, "Wrong@12345");
        }
        assertEquals(429, code(miniLogin(STUDENT, "Student@12345")));
        // 另一账号不受影响
        assertEquals(0, code(miniLogin(STUDENT2, "Student@12345")));
    }

    // ------------------------------------- 验收要点 2：锁定期间拒绝，到期后可登录且计数清零

    @Test
    void lockRejectsCorrectPasswordAndRecoversAfterExpiry() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            miniLogin(STUDENT, "Wrong@12345");
        }
        assertEquals(429, code(miniLogin(STUDENT, "Student@12345")), "锁定期间正确密码也应被拒绝");

        // 模拟 10 分钟锁定到期（失败窗口同时到期）
        InMemoryRedis.advance(Duration.ofMinutes(11));

        ResponseEntity<String> after = miniLogin(STUDENT, "Student@12345");
        assertEquals(0, code(after), after.getBody());
        assertFalse(data(after).get("token").asText().isBlank());
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(FAIL_KEY)), "登录成功后失败计数应清零");
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(LOCK_KEY)), "登录成功后锁定标记应清除");
    }

    @Test
    void successfulLoginResetsFailureCounter() throws Exception {
        for (int attempt = 0; attempt < 3; attempt++) {
            assertEquals(401, code(miniLogin(STUDENT, "Wrong@12345")));
        }
        assertEquals(0, code(miniLogin(STUDENT, "Student@12345")));
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(FAIL_KEY)));

        // 计数已清零：再失败 4 次仍不锁定，第 5 次才锁定
        for (int attempt = 0; attempt < 4; attempt++) {
            assertEquals(401, code(miniLogin(STUDENT, "Wrong@12345")));
        }
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(LOCK_KEY)));
        assertEquals(401, code(miniLogin(STUDENT, "Wrong@12345")));
        assertTrue(Boolean.TRUE.equals(redisTemplate.hasKey(LOCK_KEY)));
    }

    // ------------------------------------------------ 验收要点 3：登录拿到的 token 可用

    @Test
    void miniLoginReturnsUsableToken() throws Exception {
        ResponseEntity<String> response = miniLogin(STUDENT, "Student@12345");
        assertEquals(0, code(response));
        JsonNode payload = data(response);
        assertFalse(payload.get("token").asText().isBlank());
        assertEquals("Bearer", payload.get("tokenType").asText());
        assertTrue(payload.get("expiresIn").asLong() > 0);

        JsonNode user = payload.get("user");
        assertEquals("student01", user.get("username").asText());
        assertEquals("王浩然", user.get("realName").asText());
        assertEquals("STUDENT", user.get("role").asText());
        assertEquals(studentId.longValue(), user.get("refId").asLong());

        String token = payload.get("token").asText();
        assertEquals(0, code(exchange("/api/students/me", HttpMethod.GET, token)));
        assertEquals(0, code(exchange("/api/scores/me", HttpMethod.GET, token)));
    }

    // ------------------------------------- 验收要点 4：只返回本人已选课程，含 weekday 与节次

    @Test
    void returnsOnlyOwnEnrolledCoursesWithSchedules() throws Exception {
        Long mine = enrollOwnCourse();
        Long other = insertCourse("CS103", "计算机网络", teacherId, 40, null);
        insertSchedule(other, 3, 3, 4);
        assertEquals(0, code(postJson("/api/enrollments", student2Token, Map.of("courseId", other))));

        String token = miniLoginToken(STUDENT, "Student@12345");
        ResponseEntity<String> response = exchange(MY_COURSES, HttpMethod.GET, token);
        assertEquals(0, code(response));

        JsonNode items = data(response);
        assertEquals(1, items.size(), "只应返回本人已选课程: " + response.getBody());
        JsonNode course = items.get(0);
        assertEquals(mine.longValue(), course.get("courseId").asLong());
        assertEquals("CS102", course.get("courseNo").asText());
        assertEquals("数据结构", course.get("courseName").asText());
        assertEquals("张老师", course.get("teacherName").asText());
        assertEquals("选修", course.get("courseTypeLabel").asText());
        for (JsonNode item : items) {
            assertTrue(item.get("courseId").asLong() != other.longValue(), "不得返回他人已选课程");
        }

        JsonNode schedules = course.get("schedules");
        assertEquals(1, schedules.size());
        assertEquals(1, schedules.get(0).get("weekday").asInt());
        assertEquals(1, schedules.get(0).get("startSection").asInt());
        assertEquals(2, schedules.get(0).get("endSection").asInt());
    }

    @Test
    void returnsEmptyListWhenNothingEnrolled() throws Exception {
        String token = miniLoginToken(STUDENT, "Student@12345");
        ResponseEntity<String> response = exchange(MY_COURSES, HttpMethod.GET, token);
        assertEquals(0, code(response));
        assertTrue(data(response).isArray());
        assertEquals(0, data(response).size());
    }

    // ------------------------------------- 验收要点 5：未绑定档案 / 非学生角色明确拒绝

    @Test
    void rejectsUnboundStudentProfile() throws Exception {
        insertUser("unbound01", "Student@12345", "未绑定学生", "STUDENT", null, null);
        String token = miniLoginToken("unbound01", "Student@12345");

        ResponseEntity<String> response = exchange(MY_COURSES, HttpMethod.GET, token);
        assertEquals(403, code(response));
        assertEquals("当前账号未绑定学生档案，请联系管理员", message(response));
    }

    @Test
    void rejectsNonStudentRolesOnLoginAndCourses() throws Exception {
        ResponseEntity<String> adminLogin = miniLogin(ADMIN, "Admin@12345");
        assertEquals(403, code(adminLogin));
        assertTrue(message(adminLogin).contains("仅面向学生账号"), message(adminLogin));
        assertEquals(403, code(miniLogin(TEACHER, "Teacher@12345")));

        assertEquals(403, code(exchange(MY_COURSES, HttpMethod.GET, adminToken)));
        assertEquals(403, code(exchange(MY_COURSES, HttpMethod.GET, teacherToken)));
    }

    @Test
    void requiresAuthenticationOnMyCourses() throws Exception {
        ResponseEntity<String> response = rest.exchange(MY_COURSES, HttpMethod.GET,
                new HttpEntity<>(jsonHeaders()), String.class);
        assertEquals(401, response.getStatusCode().value());
    }

    // ------------------------------------- 验收要点 5：不泄露管理侧字段

    @Test
    void doesNotExposeAdministrativeFields() throws Exception {
        enrollOwnCourse();
        String token = miniLoginToken(STUDENT, "Student@12345");
        JsonNode course = data(exchange(MY_COURSES, HttpMethod.GET, token)).get(0);

        for (String forbidden : new String[]{"selectedCount", "capacity", "openGrades",
                "enrollStart", "enrollEnd", "studentId", "studentNo", "studentName", "clazzName"}) {
            assertFalse(course.has(forbidden), "本人课表不应返回管理侧字段: " + forbidden);
        }
    }

    // ------------------------------------------------ 验收要点 6：既有接口回归

    @Test
    void existingWebLoginAndCourseContractsUnchanged() throws Exception {
        // 既有登录仍强制图形验证码
        ResponseEntity<String> missingCaptcha = rest.postForEntity("/api/auth/login",
                new HttpEntity<>(Map.of("username", STUDENT, "password", "Student@12345"), jsonHeaders()),
                String.class);
        assertEquals(400, code(missingCaptcha));

        // 既有登录（带验证码）仍可用
        assertFalse(login(STUDENT, "Student@12345").isBlank());

        // 既有课程接口仍返回管理侧字段
        ResponseEntity<String> courses = exchange("/api/courses?page=1&size=10", HttpMethod.GET, adminToken);
        assertEquals(0, code(courses));
        assertTrue(courses.getBody().contains("selectedCount"));
        assertTrue(courses.getBody().contains("capacity"));
    }
}
