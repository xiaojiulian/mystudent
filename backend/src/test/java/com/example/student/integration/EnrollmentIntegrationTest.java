package com.example.student.integration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.entity.Enrollment;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 选课约束集成测试（AC-B5 / BR-8）：容量 / 窗口 / 重复 / 时间冲突 / 年级，退课后可重选，名单与退课越权。
 */
class EnrollmentIntegrationTest extends AbstractApiTest {

    @BeforeEach
    void setUp() throws Exception {
        seedBase();
    }

    @Test
    void capacityIsEnforced() throws Exception {
        Long limited = insertCourse("LIM1", "限选课", teacherId, 1, null);

        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", limited))));
        assertEquals(409, code(postJson("/api/enrollments", student2Token, Map.of("courseId", limited))));
        assertEquals(1, enrollmentMapper.selectCount(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getCourseId, limited)
                .eq(Enrollment::getStatus, 1)));
    }

    @Test
    void duplicateEnrollmentIsRejectedButAllowedAfterDrop() throws Exception {
        Long course = insertCourse("DUP1", "可重复选课", teacherId, 0, null);

        ResponseEntity<String> first = postJson("/api/enrollments", studentToken, Map.of("courseId", course));
        assertEquals(0, code(first));
        long enrollmentId = data(first).get("id").asLong();

        assertEquals(409, code(postJson("/api/enrollments", studentToken, Map.of("courseId", course))));

        assertEquals(200, exchange("/api/enrollments/" + enrollmentId, HttpMethod.DELETE, studentToken)
                .getStatusCode().value());
        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", course))));
    }

    @Test
    void timeConflictIsRejected() throws Exception {
        Long morning = insertCourse("T1", "周一第一节", teacherId, 0, null);
        insertSchedule(morning, 1, 1, 2);
        Long sameSlot = insertCourse("T2", "周一第二节", teacherId, 0, null);
        insertSchedule(sameSlot, 1, 2, 3);

        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", morning))));
        assertEquals(409, code(postJson("/api/enrollments", studentToken, Map.of("courseId", sameSlot))));

        // 不冲突的时段可选
        Long otherSlot = insertCourse("T3", "周一第五节", teacherId, 0, null);
        insertSchedule(otherSlot, 1, 5, 6);
        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", otherSlot))));
    }

    @Test
    void enrollmentWindowIsEnforced() throws Exception {
        Long notStarted = insertCourse("W1", "未开始选课", teacherId, 0, null,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(3));
        Long ended = insertCourse("W2", "已结束选课", teacherId, 0, null,
                LocalDateTime.now().minusDays(3), LocalDateTime.now().minusDays(1));
        Long open = insertCourse("W3", "进行中", teacherId, 0, null,
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));

        assertEquals(409, code(postJson("/api/enrollments", studentToken, Map.of("courseId", notStarted))));
        assertEquals(409, code(postJson("/api/enrollments", studentToken, Map.of("courseId", ended))));
        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", open))));
    }

    @Test
    void gradeRestrictionIsEnforced() throws Exception {
        Long otherGrade = insertCourse("G1", "仅限2023级", teacherId, 0, "2023");
        Long sameGrade = insertCourse("G2", "2024级可修", teacherId, 0, "2024");

        assertEquals(409, code(postJson("/api/enrollments", studentToken, Map.of("courseId", otherGrade))));
        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", sameGrade))));
    }

    @Test
    void availableListCarriesReasonAndRosterIsScoped() throws Exception {
        Long full = insertCourse("A1", "已满课程", teacherId, 1, null);
        assertEquals(0, code(postJson("/api/enrollments", studentToken, Map.of("courseId", full))));

        JsonNode available = data(exchange("/api/enrollments/available", HttpMethod.GET, student2Token));
        assertTrue(available.isArray() && available.size() > 0);
        JsonNode fullItem = null;
        for (JsonNode item : available) {
            if (item.get("courseId").asLong() == full) {
                fullItem = item;
            }
        }
        assertNotNull(fullItem, "可选课程列表应包含已满课程并给出原因");
        assertEquals(false, fullItem.get("enrollable").asBoolean());
        assertEquals("人数已满", fullItem.get("reason").asText());
        assertEquals(1, fullItem.get("selectedCount").asLong());

        // 授课教师可查名单；学生无权
        JsonNode roster = data(exchange("/api/courses/" + full + "/enrollments", HttpMethod.GET, teacherToken));
        assertEquals(1, roster.size());
        assertEquals("20240001", roster.get(0).get("studentNo").asText());
        assertEquals(403, code(exchange("/api/courses/" + full + "/enrollments", HttpMethod.GET, studentToken)));
    }

    @Test
    void studentsCannotDropOthersEnrollment() throws Exception {
        Long course = insertCourse("D1", "退课越权", teacherId, 0, null);
        ResponseEntity<String> created = postJson("/api/enrollments", studentToken, Map.of("courseId", course));
        long enrollmentId = data(created).get("id").asLong();

        ResponseEntity<String> foreignDrop = exchange("/api/enrollments/" + enrollmentId, HttpMethod.DELETE,
                student2Token);
        assertEquals(403, code(foreignDrop));
        assertEquals(1, enrollmentMapper.selectCount(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getId, enrollmentId)));
    }
}
