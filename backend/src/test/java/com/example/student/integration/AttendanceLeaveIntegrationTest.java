package com.example.student.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 考勤 / 请假联动集成测试（AC-B7 / BR-5，F-4 回归）：
 * - 审批通过只把「缺勤」改写为「请假」，不回撤已确认的「出勤」；
 * - 驳回不会误伤由其它已通过请假写入的「请假」记录（leave_id 精确回滚）。
 */
class AttendanceLeaveIntegrationTest extends AbstractApiTest {

    private LocalDate today;

    @BeforeEach
    void setUp() throws Exception {
        seedBase();
        today = LocalDate.now();
    }

    /** 点名并返回受影响条数（data）；响应 code 必须为 0。 */
    private int take(Long student, int status) throws Exception {
        ResponseEntity<String> response = postJson("/api/attendance/take", teacherToken,
                Map.of("courseId", courseId,
                        "attendanceDate", today.toString(),
                        "records", List.of(Map.of("studentId", student, "status", status))));
        assertEquals(0, code(response), "点名应成功: " + response.getBody());
        return data(response).asInt();
    }

    private int attendanceStatus(Long student) throws Exception {
        JsonNode page = data(exchange("/api/attendance?courseId=" + courseId + "&studentId=" + student,
                HttpMethod.GET, teacherToken));
        JsonNode records = page.get("records");
        return records.isEmpty() ? -1 : records.get(0).get("status").asInt();
    }

    /** 考勤记录的来源请假申请 id（leave_id），无则 null。 */
    private Long attendanceLeaveId(Long student) {
        return jdbcTemplate.queryForObject(
                "SELECT leave_id FROM attendance WHERE student_id = ? AND course_id = ? AND attendance_date = ?",
                Long.class, student, courseId, java.sql.Date.valueOf(today));
    }

    private long submitLeave(String token, String reason) throws Exception {
        ResponseEntity<String> created = postJson("/api/leaves", token,
                Map.of("courseId", courseId,
                        "startTime", today.atStartOfDay().toString(),
                        "endTime", today.atTime(23, 59, 59).toString(),
                        "reason", reason));
        assertEquals(0, code(created), "请假提交应成功: " + created.getBody());
        return data(created).get("id").asLong();
    }

    @Test
    void approvalDoesNotOverwriteConfirmedAttendance() throws Exception {
        // 先点名「出勤」
        assertEquals(1, take(studentId, 1));
        assertEquals(1, attendanceStatus(studentId));

        // 再提交并审批通过覆盖当日的请假
        long leaveId = submitLeave(studentToken, "病假");
        assertEquals(0, code(exchange("/api/leaves/" + leaveId + "/approve?remark=同意", HttpMethod.POST, teacherToken)));

        // F-4：已确认的出勤不得被改写为请假，也不应归属该请假申请
        assertEquals(1, attendanceStatus(studentId), "审批通过不应回撤已确认的出勤");
        assertEquals(null, attendanceLeaveId(studentId), "未改写的出勤不应记录请假来源");
    }

    @Test
    void approvalConvertsAbsentToLeave() throws Exception {
        assertEquals(1, take(student2Id, 4));
        assertEquals(4, attendanceStatus(student2Id));

        long leaveId = submitLeave(student2Token, "事假");
        assertEquals(0, code(exchange("/api/leaves/" + leaveId + "/approve?remark=同意", HttpMethod.POST, teacherToken)));

        // BR-5 主路径：缺勤 → 请假，并记录来源申请（供精确回滚）
        assertEquals(3, attendanceStatus(student2Id));
        assertEquals(leaveId, attendanceLeaveId(student2Id));
    }

    @Test
    void rejectionDoesNotClobberOtherApprovedLeave() throws Exception {
        // 申请 A：缺勤 → 审批通过 → 请假
        assertEquals(1, take(student2Id, 4));
        long approvedId = submitLeave(student2Token, "事假 A");
        assertEquals(0, code(exchange("/api/leaves/" + approvedId + "/approve", HttpMethod.POST, teacherToken)));
        assertEquals(3, attendanceStatus(student2Id));

        // 申请 B：同日待审批 → 驳回（revertLeave 只会回滚属于 B 的记录，此处没有任何记录属于 B）
        long pendingId = submitLeave(student2Token, "事假 B");
        assertEquals(0, code(exchange("/api/leaves/" + pendingId + "/reject?remark=不予批准", HttpMethod.POST, teacherToken)));

        // F-4：A 写入的「请假」记录不得被 B 的驳回误改为缺勤
        assertEquals(3, attendanceStatus(student2Id), "驳回 B 不应误伤 A 的已通过请假记录");
        assertEquals(approvedId, attendanceLeaveId(student2Id), "归属仍应指向 A");
    }

    @Test
    void leaveApprovalIsRecordedAndStatsStayConsistent() throws Exception {
        assertEquals(1, take(studentId, 4));
        long leaveId = submitLeave(studentToken, "病假");
        assertEquals(0, code(exchange("/api/leaves/" + leaveId + "/approve", HttpMethod.POST, teacherToken)));

        JsonNode stats = data(exchange("/api/attendance/stats?courseId=" + courseId + "&studentId=" + studentId,
                HttpMethod.GET, teacherToken));
        assertEquals(1, stats.get("leaveCount").asLong());
        assertEquals(0, stats.get("absent").asLong());
        assertEquals(1, stats.get("total").asLong());
        // 请假计入应到，不计出勤：出勤率 = 0
        assertEquals(0.0, stats.get("rate").asDouble(), 0.001);
    }

    @Test
    void malformedLeaveBodyIsRejectedWithoutAdjustingAttendance() throws Exception {
        assertEquals(1, take(studentId, 1));
        // end < start → 400，考勤不受影响
        assertEquals(400, code(postJson("/api/leaves", studentToken,
                Map.of("startTime", LocalDateTime.now().toString(),
                        "endTime", LocalDateTime.now().minusDays(1).toString(),
                        "reason", "时间倒置"))));
        assertEquals(1, attendanceStatus(studentId));
    }

    /**
     * 请假状态码契约（与 DictUtil.leaveStatus / 建表注释一致）：
     * 0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销。
     *
     * <p>前端审批页依赖「待审批 = 0」判断操作列是否显示通过/驳回。此前前端字典错位成 1..4，
     * 学生提交的待审批申请（0）在教师/管理员页面被渲染为「已处理」，无法审批。此用例锁住口径。
     */
    @Test
    void leaveStatusContractIsZeroBasedAndApprovalFlows() throws Exception {
        long pendingId = submitLeave(studentToken, "契约校验");

        JsonNode mine = data(exchange("/api/leaves/me", HttpMethod.GET, studentToken));
        assertEquals(0, mine.get(0).get("status").asInt(), "待审批状态码应为 0");
        assertEquals("待审批", mine.get(0).get("statusLabel").asText());

        // 教师审批列表按 status=0 过滤应命中该待审批申请（前端筛选下拉同样传 0）
        JsonNode pendingPage = data(exchange("/api/leaves?page=1&size=10&status=0",
                HttpMethod.GET, teacherToken));
        assertEquals(pendingId, pendingPage.get("records").get(0).get("id").asLong(),
                "status=0 过滤应命中待审批申请");

        // 审批通过 → 1 已通过
        assertEquals(0, code(exchange("/api/leaves/" + pendingId + "/approve", HttpMethod.POST, teacherToken)));
        JsonNode approved = data(exchange("/api/leaves?page=1&size=10&status=1", HttpMethod.GET, teacherToken));
        assertEquals(pendingId, approved.get("records").get(0).get("id").asLong(), "通过后状态应为 1");
        assertEquals("已通过", approved.get("records").get(0).get("statusLabel").asText());

        // 另一条申请驳回 → 2 已驳回；撤销 → 3 已撤销
        long rejectedId = submitLeave(studentToken, "契约校验-驳回");
        assertEquals(0, code(exchange("/api/leaves/" + rejectedId + "/reject?remark=不予批准",
                HttpMethod.POST, teacherToken)));
        JsonNode rejected = data(exchange("/api/leaves?page=1&size=10&status=2", HttpMethod.GET, teacherToken));
        assertEquals(rejectedId, rejected.get("records").get(0).get("id").asLong(), "驳回后状态应为 2");

        long cancelledId = submitLeave(studentToken, "契约校验-撤销");
        assertEquals(0, code(exchange("/api/leaves/" + cancelledId + "/cancel", HttpMethod.POST, studentToken)));
        JsonNode cancelled = data(exchange("/api/leaves/me", HttpMethod.GET, studentToken));
        assertEquals(3, cancelled.get(0).get("status").asInt(), "撤销后状态应为 3");
        assertEquals("已撤销", cancelled.get(0).get("statusLabel").asText());
    }

    /**
     * F-4 回归：前端 el-date-picker 以 `yyyy-MM-dd HH:mm:ss` 提交（value-format），
     * 后端必须能反序列化（此前只认 ISO-8601 的 `T`，导致 /api/leaves 报 400）。
     */
    @Test
    void leaveAcceptsSpaceSeparatedDateTimeFromFrontend() throws Exception {
        assertEquals(1, take(student2Id, 4));

        ResponseEntity<String> created = postJson("/api/leaves", student2Token,
                Map.of("courseId", courseId,
                        "startTime", today + " 00:00:00",
                        "endTime", today + " 23:59:59",
                        "reason", "湿式双"));
        assertEquals(0, code(created), "yyyy-MM-dd HH:mm:ss 应能提交成功: " + created.getBody());
        JsonNode body = data(created);
        assertEquals(today + " 00:00:00", body.get("startTime").asText(), "响应时间格式应保持一致");
        assertEquals(today + " 23:59:59", body.get("endTime").asText());

        long leaveId = body.get("id").asLong();
        assertEquals(0, code(exchange("/api/leaves/" + leaveId + "/approve", HttpMethod.POST, teacherToken)));
        assertEquals(3, attendanceStatus(student2Id), "该格式提交的请假审批后仍应正常改写考勤");
    }

    /** 非法日期时间格式应返回业务码 400（而不是落到兜底 500）。 */
    @Test
    void unsupportedDateTimeFormatReturnsBadRequest() throws Exception {
        assertEquals(1, take(studentId, 1));
        assertEquals(400, code(postJson("/api/leaves", studentToken,
                Map.of("courseId", courseId,
                        "startTime", "2026/12/13 00:00:00",
                        "endTime", "2026/12/14 00:00:00",
                        "reason", "格式错误"))));
        assertEquals(1, attendanceStatus(studentId), "参数格式错误不应影响既有考勤");
    }
}
