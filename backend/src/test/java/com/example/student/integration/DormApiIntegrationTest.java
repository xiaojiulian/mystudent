package com.example.student.integration;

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
 * 宿舍管理端到端集成测试（H2 + 真实 HTTP）：权限、分配/退宿、调宿状态机、
 * 唯一性与复用、容量与删除保护、已占用改号、学生删除保护与历史追溯。
 */
class DormApiIntegrationTest extends AbstractApiTest {

    @BeforeEach
    void setUp() throws Exception {
        seedBase();
    }

    // ------------------------------------------------------------- helpers

    private long createBuilding(String no, String name, int gender) throws Exception {
        ResponseEntity<String> response = postJson("/api/dorm/buildings", adminToken,
                Map.of("buildingNo", no, "name", name, "gender", gender, "floors", 6));
        assertEquals(0, code(response), response.getBody());
        return data(response).get("id").asLong();
    }

    private long createRoom(long buildingId, String roomNo, int capacity) throws Exception {
        ResponseEntity<String> response = postJson("/api/dorm/rooms", adminToken,
                Map.of("buildingId", buildingId, "roomNo", roomNo, "floor", 1, "capacity", capacity));
        assertEquals(0, code(response), response.getBody());
        return data(response).get("id").asLong();
    }

    private long createBed(long roomId, String bedNo) throws Exception {
        ResponseEntity<String> response = postJson("/api/dorm/beds", adminToken,
                Map.of("roomId", roomId, "bedNo", bedNo));
        assertEquals(0, code(response), response.getBody());
        return data(response).get("id").asLong();
    }

    private void assign(long studentId, long bedId) throws Exception {
        ResponseEntity<String> response = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", studentId, "bedId", bedId));
        assertEquals(0, code(response), response.getBody());
    }

    private JsonNode beds(long roomId) throws Exception {
        ResponseEntity<String> response = exchange("/api/dorm/rooms/" + roomId + "/beds",
                HttpMethod.GET, adminToken);
        assertEquals(0, code(response), response.getBody());
        return data(response);
    }

    private JsonNode findBed(long roomId, long bedId) throws Exception {
        for (JsonNode row : beds(roomId)) {
            if (row.get("id").asLong() == bedId) {
                return row;
            }
        }
        return null;
    }

    private long activeAssignmentId(String studentNo) throws Exception {
        ResponseEntity<String> response = exchange(
                "/api/dorm/assignments?status=1&size=100&studentKeyword=" + studentNo,
                HttpMethod.GET, adminToken);
        assertEquals(0, code(response), response.getBody());
        JsonNode records = data(response).get("records");
        assertEquals(1, records.size(), response.getBody());
        return records.get(0).get("id").asLong();
    }

    // ------------------------------------------------------------- tests

    @Test
    void dormEndpointsRejectTeacherAndStudent() throws Exception {
        assertEquals(403, code(exchange("/api/dorm/buildings", HttpMethod.GET, teacherToken)));
        assertEquals(403, code(exchange("/api/dorm/buildings", HttpMethod.GET, studentToken)));
        assertEquals(403, code(postJson("/api/dorm/buildings", teacherToken,
                Map.of("buildingNo", "B01", "name", "一号楼", "gender", 1, "floors", 6))));
        assertEquals(403, code(exchange("/api/dorm/transfers", HttpMethod.GET, studentToken)));
        assertEquals(0, code(exchange("/api/dorm/buildings", HttpMethod.GET, adminToken)));
    }

    @Test
    void assignAndCheckoutFlowUpdatesBedAndKeepsHistory() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long roomId = createRoom(buildingId, "101", 2);
        long bed1 = createBed(roomId, "1");
        long bed2 = createBed(roomId, "2");

        assign(studentId, bed1);

        JsonNode occupied = findBed(roomId, bed1);
        assertNotNull(occupied);
        assertEquals(1, occupied.get("status").asInt());
        assertEquals("王浩然", occupied.get("studentName").asText());
        assertEquals("20240001", occupied.get("studentNo").asText());
        assertEquals("计算机2401班", occupied.get("clazzName").asText());

        // 已分配再分配 -> 409
        ResponseEntity<String> duplicate = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", studentId, "bedId", bed2));
        assertEquals(409, code(duplicate), duplicate.getBody());

        long assignmentId = activeAssignmentId("20240001");
        ResponseEntity<String> checkout = exchange("/api/dorm/assignments/" + assignmentId + "/checkout",
                HttpMethod.POST, adminToken);
        assertEquals(0, code(checkout), checkout.getBody());

        assertEquals(0, findBed(roomId, bed1).get("status").asInt());
        ResponseEntity<String> history = exchange("/api/dorm/assignments?status=2&size=100",
                HttpMethod.GET, adminToken);
        assertEquals(1, data(history).get("total").asLong());

        // 退宿后可再次分配
        assign(studentId, bed2);
        assertEquals(1, findBed(roomId, bed2).get("status").asInt());
    }

    @Test
    void assignmentValidationRejectsNonEnrolledGenderAndCapacity() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long roomId = createRoom(buildingId, "101", 1);
        long bedId = createBed(roomId, "1");

        jdbcTemplate.update("UPDATE student SET status = 2 WHERE id = ?", student2Id);
        ResponseEntity<String> nonEnrolled = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", student2Id, "bedId", bedId));
        assertEquals(409, code(nonEnrolled), nonEnrolled.getBody());
        assertEquals("仅在读学生可分配宿舍", objectMapper.readTree(nonEnrolled.getBody())
                .get("message").asText());

        jdbcTemplate.update("UPDATE student SET status = 1, gender = 2 WHERE id = ?", student2Id);
        ResponseEntity<String> gender = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", student2Id, "bedId", bedId));
        assertEquals(409, code(gender), gender.getBody());
        assertEquals("学生性别与房间性别不一致", objectMapper.readTree(gender.getBody())
                .get("message").asText());

        // 房间已满：容量 1 的床位被占用后，另一学生分配同房间新床位 -> 容量 409
        assign(studentId, bedId);
        jdbcTemplate.update("INSERT INTO dorm_bed (room_id, bed_no, status, deleted) VALUES (?, '2', 0, 0)",
                roomId);
        Long bed2 = jdbcTemplate.queryForObject(
                "SELECT id FROM dorm_bed WHERE room_id = ? AND bed_no = '2'", Long.class, roomId);
        jdbcTemplate.update("UPDATE student SET gender = 1 WHERE id = ?", student2Id);
        ResponseEntity<String> full = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", student2Id, "bedId", bed2));
        assertEquals(409, code(full), full.getBody());
        assertEquals("该房间床位已满", objectMapper.readTree(full.getBody())
                .get("message").asText());
    }

    @Test
    void transferApproveMovesBedAndKeepsHistory() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long room1 = createRoom(buildingId, "101", 2);
        long bed1 = createBed(room1, "1");
        long targetRoom = createRoom(buildingId, "102", 2);
        long targetBed = createBed(targetRoom, "1");

        assign(studentId, bed1);

        ResponseEntity<String> created = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", targetBed, "reason", "调整宿舍"));
        assertEquals(0, code(created), created.getBody());
        long transferId = data(created).get("id").asLong();

        ResponseEntity<String> approved = postJson("/api/dorm/transfers/" + transferId + "/approve",
                adminToken, Map.of("remark", "同意"));
        assertEquals(0, code(approved), approved.getBody());

        assertEquals(0, findBed(room1, bed1).get("status").asInt());
        assertEquals(1, findBed(targetRoom, targetBed).get("status").asInt());

        ResponseEntity<String> history = exchange("/api/dorm/students/" + studentId + "/history",
                HttpMethod.GET, adminToken);
        assertEquals(0, code(history), history.getBody());
        JsonNode body = data(history);
        assertEquals(2, body.get("assignments").size());
        assertEquals(1, body.get("transfers").size());
        assertEquals(1, body.get("transfers").get(0).get("status").asInt());
        assertEquals(false, body.get("studentDeleted").asBoolean());

        // 重复审批 -> 409
        ResponseEntity<String> repeat = postJson("/api/dorm/transfers/" + transferId + "/approve",
                adminToken, Map.of());
        assertEquals(409, code(repeat), repeat.getBody());
    }

    @Test
    void transferRejectAndCancelDoNotChangeBeds() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long room1 = createRoom(buildingId, "101", 2);
        long bed1 = createBed(room1, "1");
        long targetRoom = createRoom(buildingId, "102", 2);
        long targetBed = createBed(targetRoom, "1");
        assign(studentId, bed1);

        ResponseEntity<String> created = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", targetBed, "reason", "调整宿舍"));
        long transferId = data(created).get("id").asLong();

        // 驳回未填意见 -> 400
        assertEquals(400, code(postJson("/api/dorm/transfers/" + transferId + "/reject",
                adminToken, Map.of("remark", " "))));

        assertEquals(0, code(postJson("/api/dorm/transfers/" + transferId + "/reject",
                adminToken, Map.of("remark", "不同意"))));
        assertEquals(1, findBed(room1, bed1).get("status").asInt());
        assertEquals(0, findBed(targetRoom, targetBed).get("status").asInt());

        // 再次发起后撤销
        ResponseEntity<String> again = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", targetBed, "reason", "再次申请"));
        long againId = data(again).get("id").asLong();
        assertEquals(0, code(postJson("/api/dorm/transfers/" + againId + "/cancel", adminToken, Map.of())));
        assertEquals(409, code(postJson("/api/dorm/transfers/" + againId + "/cancel", adminToken, Map.of())));
    }

    @Test
    void uniquenessAndReuseAfterLogicalDelete() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);

        ResponseEntity<String> duplicateBuilding = postJson("/api/dorm/buildings", adminToken,
                Map.of("buildingNo", "B01", "name", "重复楼栋", "gender", 1, "floors", 6));
        assertEquals(409, code(duplicateBuilding), duplicateBuilding.getBody());

        long roomId = createRoom(buildingId, "101", 2);
        assertEquals(409, code(postJson("/api/dorm/rooms", adminToken,
                Map.of("buildingId", buildingId, "roomNo", "101", "floor", 1, "capacity", 2))));

        long bedId = createBed(roomId, "1");
        assertEquals(409, code(postJson("/api/dorm/beds", adminToken,
                Map.of("roomId", roomId, "bedNo", "1"))));

        // 有子级不可删除
        assertEquals(409, code(exchange("/api/dorm/buildings/" + buildingId,
                HttpMethod.DELETE, adminToken)));
        assertEquals(409, code(exchange("/api/dorm/rooms/" + roomId,
                HttpMethod.DELETE, adminToken)));

        // 逻辑删除后编号可复用
        assertEquals(0, code(exchange("/api/dorm/beds/" + bedId, HttpMethod.DELETE, adminToken)));
        assertTrue(createBed(roomId, "1") > 0);
    }

    @Test
    void capacityAndDisableProtectionAndStudentDeleteGuard() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long roomId = createRoom(buildingId, "101", 2);
        long bed1 = createBed(roomId, "1");
        long bed2 = createBed(roomId, "2");

        assign(studentId, bed1);
        assign(student2Id, bed2);

        // 容量小于已住 -> 409
        assertEquals(409, code(putJson("/api/dorm/rooms/" + roomId, adminToken,
                Map.of("buildingId", buildingId, "roomNo", "101", "floor", 1, "capacity", 1))));
        // 有在住学生不可停用房间/楼栋
        assertEquals(409, code(putJson("/api/dorm/rooms/" + roomId + "/status?status=0",
                adminToken, Map.of())));
        assertEquals(409, code(putJson("/api/dorm/buildings/" + buildingId + "/status?status=0",
                adminToken, Map.of())));

        // 删除在住学生 -> 409（BR-17 / AC-21）
        ResponseEntity<String> deleteStudent = exchange("/api/students/" + studentId,
                HttpMethod.DELETE, adminToken);
        assertEquals(409, code(deleteStudent), deleteStudent.getBody());
        assertEquals("该学生仍在住，请先办理退宿", objectMapper.readTree(deleteStudent.getBody())
                .get("message").asText());
        assertEquals(0, code(exchange("/api/students/" + studentId, HttpMethod.GET, adminToken)));

        // 已占用床位不可改号（D-21）
        assertEquals(409, code(putJson("/api/dorm/beds/" + bed1, adminToken, Map.of("bedNo", "9"))));

        // 退宿后删除学生成功，历史保留且标记 studentDeleted
        long assignmentId = activeAssignmentId("20240001");
        assertEquals(0, code(exchange("/api/dorm/assignments/" + assignmentId + "/checkout",
                HttpMethod.POST, adminToken)));
        assertEquals(0, code(exchange("/api/students/" + studentId, HttpMethod.DELETE, adminToken)));

        ResponseEntity<String> history = exchange("/api/dorm/students/" + studentId + "/history",
                HttpMethod.GET, adminToken);
        assertEquals(0, code(history), history.getBody());
        assertTrue(data(history).get("studentDeleted").asBoolean());
        assertEquals(1, data(history).get("assignments").size());

        // 退宿后床位可改号
        assertEquals(0, code(putJson("/api/dorm/beds/" + bed1, adminToken, Map.of("bedNo", "9"))));
    }

    @Test
    void fullRoomTransferRejectedAndBuildingOptionsFilterByGender() throws Exception {
        long maleBuilding = createBuilding("B01", "一号楼", 1);
        createBuilding("B02", "二号楼", 2);
        long roomId = createRoom(maleBuilding, "101", 2);
        long bed1 = createBed(roomId, "1");
        long bed2 = createBed(roomId, "2");
        // 额外插入一张空闲床位（不增加容量）：满员房间内同房间换床应被容量校验拒绝。
        jdbcTemplate.update("INSERT INTO dorm_bed (room_id, bed_no, status, deleted) VALUES (?, '3', 0, 0)",
                roomId);
        Long bed3 = jdbcTemplate.queryForObject(
                "SELECT id FROM dorm_bed WHERE room_id = ? AND bed_no = '3'", Long.class, roomId);
        assign(studentId, bed1);
        assign(student2Id, bed2);

        // 满员房间内换床 -> 409（Q-17 / C-02）
        ResponseEntity<String> full = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", bed3, "reason", "同房间换床"));
        assertEquals(409, code(full), full.getBody());
        assertEquals("该房间床位已满", objectMapper.readTree(full.getBody()).get("message").asText());

        ResponseEntity<String> options = exchange("/api/dorm/buildings/options?gender=1",
                HttpMethod.GET, adminToken);
        assertEquals(0, code(options), options.getBody());
        assertEquals(1, data(options).size());
    }

    @Test
    void assignmentRejectsMaintenanceBedAndDisabledRoomBuilding() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long roomId = createRoom(buildingId, "101", 2);
        long bed1 = createBed(roomId, "1");
        long bed2 = createBed(roomId, "2");

        // 维修床位 -> 409
        assertEquals(0, code(putJson("/api/dorm/beds/" + bed2 + "/status?status=2",
                adminToken, Map.of())));
        ResponseEntity<String> maintenance = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", studentId, "bedId", bed2));
        assertEquals(409, code(maintenance), maintenance.getBody());
        assertEquals("该床位维修停用中",
                objectMapper.readTree(maintenance.getBody()).get("message").asText());

        // 维修房间 -> 409
        assertEquals(0, code(putJson("/api/dorm/rooms/" + roomId + "/status?status=2",
                adminToken, Map.of())));
        ResponseEntity<String> disabledRoom = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", studentId, "bedId", bed1));
        assertEquals(409, code(disabledRoom), disabledRoom.getBody());
        assertEquals("该房间已停用或维修中",
                objectMapper.readTree(disabledRoom.getBody()).get("message").asText());

        // 停用楼栋 -> 409
        assertEquals(0, code(putJson("/api/dorm/rooms/" + roomId + "/status?status=1",
                adminToken, Map.of())));
        assertEquals(0, code(putJson("/api/dorm/buildings/" + buildingId + "/status?status=0",
                adminToken, Map.of())));
        ResponseEntity<String> disabledBuilding = postJson("/api/dorm/assignments", adminToken,
                Map.of("studentId", studentId, "bedId", bed1));
        assertEquals(409, code(disabledBuilding), disabledBuilding.getBody());
        assertEquals("该楼栋已停用",
                objectMapper.readTree(disabledBuilding.getBody()).get("message").asText());
    }

    @Test
    void checkoutAutoCancelsPendingTransferAndAllowsNewRequest() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long room1 = createRoom(buildingId, "101", 2);
        long bed1 = createBed(room1, "1");
        long room2 = createRoom(buildingId, "102", 2);
        long bed2 = createBed(room2, "1");

        assign(studentId, bed1);
        ResponseEntity<String> created = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", bed2, "reason", "调整宿舍"));
        assertEquals(0, code(created), created.getBody());

        long assignmentId = activeAssignmentId("20240001");
        assertEquals(0, code(exchange("/api/dorm/assignments/" + assignmentId + "/checkout",
                HttpMethod.POST, adminToken)));

        // 退宿同事务自动撤销在途待审批申请（D-20 / R-17）
        ResponseEntity<String> cancelled = exchange("/api/dorm/transfers?status=3&size=100",
                HttpMethod.GET, adminToken);
        assertEquals(0, code(cancelled), cancelled.getBody());
        assertEquals(1, data(cancelled).get("total").asLong());
        assertEquals(3, data(cancelled).get("records").get(0).get("status").asInt());

        // 重新分配后可再次发起（旧待审批不阻塞）
        assign(studentId, bed1);
        ResponseEntity<String> again = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", bed2, "reason", "再次申请"));
        assertEquals(0, code(again), again.getBody());
    }

    @Test
    void historyKeepsBedLabelsAfterDimensionsDeleted() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long roomId = createRoom(buildingId, "101", 2);
        long bedId = createBed(roomId, "1");

        assign(studentId, bedId);
        long assignmentId = activeAssignmentId("20240001");
        assertEquals(0, code(exchange("/api/dorm/assignments/" + assignmentId + "/checkout",
                HttpMethod.POST, adminToken)));

        assertEquals(0, code(exchange("/api/dorm/beds/" + bedId, HttpMethod.DELETE, adminToken)));
        assertEquals(0, code(exchange("/api/dorm/rooms/" + roomId, HttpMethod.DELETE, adminToken)));
        assertEquals(0, code(exchange("/api/dorm/buildings/" + buildingId, HttpMethod.DELETE, adminToken)));

        ResponseEntity<String> history = exchange("/api/dorm/students/" + studentId + "/history",
                HttpMethod.GET, adminToken);
        assertEquals(0, code(history), history.getBody());
        JsonNode assignments = data(history).get("assignments");
        assertEquals(1, assignments.size());
        assertEquals("B01", assignments.get(0).get("buildingNo").asText());
        assertEquals("101", assignments.get(0).get("roomNo").asText());
        assertEquals("1", assignments.get(0).get("bedNo").asText());
        assertEquals("B01-101-1", assignments.get(0).get("bedLabel").asText());
    }

    @Test
    void approveRejectedWhenTargetRoomFilledAfterSubmitWithoutSideEffects() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long room1 = createRoom(buildingId, "101", 2);
        long bedA = createBed(room1, "1");
        long room2 = createRoom(buildingId, "102", 1);
        long bedB = createBed(room2, "1");
        // 容量为 1 的房间通过接口不能再建第 2 张床，直接插入以构造「目标床空闲但房间已满」场景。
        jdbcTemplate.update("INSERT INTO dorm_bed (room_id, bed_no, status, deleted) VALUES (?, '2', 0, 0)",
                room2);
        Long bedC = jdbcTemplate.queryForObject(
                "SELECT id FROM dorm_bed WHERE room_id = ? AND bed_no = '2'", Long.class, room2);

        assign(studentId, bedA);
        ResponseEntity<String> created = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", bedB, "reason", "调整宿舍"));
        assertEquals(0, code(created), created.getBody());
        long transferId = data(created).get("id").asLong();

        // 提交后目标房间被填满（occupied == capacity），目标床位本身仍空闲
        assign(student2Id, bedC);

        ResponseEntity<String> approved = postJson("/api/dorm/transfers/" + transferId + "/approve",
                adminToken, Map.of("remark", "同意"));
        assertEquals(409, code(approved), approved.getBody());
        assertEquals("该房间床位已满",
                objectMapper.readTree(approved.getBody()).get("message").asText());

        // 无副作用：原床位仍占用、目标床位仍空闲、申请仍待审批
        assertEquals(1, findBed(room1, bedA).get("status").asInt());
        assertEquals(0, findBed(room2, bedB).get("status").asInt());
        ResponseEntity<String> pending = exchange("/api/dorm/transfers?status=0&size=100",
                HttpMethod.GET, adminToken);
        assertEquals(1, data(pending).get("total").asLong());
        assertEquals(transferId, data(pending).get("records").get(0).get("id").asLong());
    }

    @Test
    void dbInvariantsHoldAfterAssignTransferAndCheckout() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        long room1 = createRoom(buildingId, "101", 2);
        long bed1 = createBed(room1, "1");
        long bed2 = createBed(room1, "2");
        long room2 = createRoom(buildingId, "102", 2);
        long targetBed = createBed(room2, "1");

        assign(studentId, bed1);
        assign(student2Id, bed2);
        ResponseEntity<String> created = postJson("/api/dorm/transfers", adminToken,
                Map.of("studentId", studentId, "toBedId", targetBed, "reason", "调整宿舍"));
        assertEquals(0, code(created), created.getBody());
        long transferId = data(created).get("id").asLong();
        assertEquals(0, code(postJson("/api/dorm/transfers/" + transferId + "/approve",
                adminToken, Map.of("remark", "同意"))));
        long assignment2 = activeAssignmentId("20240002");
        assertEquals(0, code(exchange("/api/dorm/assignments/" + assignment2 + "/checkout",
                HttpMethod.POST, adminToken)));

        // design §5.8 / AC-18：以下 6 组不变量查询均应返回 0 行。
        assertInvariantEmpty("""
                SELECT b.id FROM dorm_bed b
                WHERE b.deleted = 0 AND b.status = 1
                  AND NOT EXISTS (SELECT 1 FROM dorm_assignment a
                                  WHERE a.deleted = 0 AND a.status = 1 AND a.bed_id = b.id)
                """);
        assertInvariantEmpty("""
                SELECT a.id FROM dorm_assignment a
                JOIN dorm_bed b ON b.id = a.bed_id
                WHERE a.deleted = 0 AND a.status = 1
                  AND (b.deleted = 1 OR b.status <> 1)
                """);
        assertInvariantEmpty("""
                SELECT student_id FROM dorm_assignment
                WHERE deleted = 0 AND status = 1
                GROUP BY student_id HAVING COUNT(*) > 1
                """);
        assertInvariantEmpty("""
                SELECT bed_id FROM dorm_assignment
                WHERE deleted = 0 AND status = 1
                GROUP BY bed_id HAVING COUNT(*) > 1
                """);
        assertInvariantEmpty("""
                SELECT a.id FROM dorm_assignment a
                JOIN dorm_bed b ON b.id = a.bed_id
                JOIN dorm_room r ON r.id = b.room_id
                WHERE a.deleted = 0 AND a.status = 1
                  AND (a.room_id <> b.room_id OR a.building_id <> r.building_id)
                """);
        assertInvariantEmpty("""
                SELECT r.id FROM dorm_room r
                WHERE r.deleted = 0
                  AND (SELECT COUNT(*) FROM dorm_bed b
                       WHERE b.room_id = r.id AND b.deleted = 0 AND b.status = 1) > r.capacity
                """);
        assertInvariantEmpty("""
                SELECT a.id FROM dorm_assignment a
                JOIN student s ON s.id = a.student_id
                WHERE a.deleted = 0 AND a.status = 1 AND s.deleted = 1
                """);
    }

    private void assertInvariantEmpty(String sql) {
        assertTrue(jdbcTemplate.queryForList(sql).isEmpty(), "不变量被破坏: " + sql);
    }

    @Test
    void buildingRoomBedCrudAndStatusToggleSucceed() throws Exception {
        long buildingId = createBuilding("B01", "一号楼", 1);
        ResponseEntity<String> building = exchange("/api/dorm/buildings/" + buildingId,
                HttpMethod.GET, adminToken);
        assertEquals(0, code(building), building.getBody());
        assertEquals("一号楼", data(building).get("name").asText());

        assertEquals(0, code(putJson("/api/dorm/buildings/" + buildingId, adminToken,
                Map.of("buildingNo", "B01", "name", "一号楼A", "gender", 1,
                        "floors", 8, "remark", "南侧"))));
        ResponseEntity<String> updatedBuilding = exchange("/api/dorm/buildings/" + buildingId,
                HttpMethod.GET, adminToken);
        assertEquals("一号楼A", data(updatedBuilding).get("name").asText());
        assertEquals(8, data(updatedBuilding).get("floors").asInt());

        long roomId = createRoom(buildingId, "101", 2);
        ResponseEntity<String> room = exchange("/api/dorm/rooms/" + roomId,
                HttpMethod.GET, adminToken);
        assertEquals(0, code(room), room.getBody());
        assertEquals("101", data(room).get("room").get("roomNo").asText());

        assertEquals(0, code(putJson("/api/dorm/rooms/" + roomId, adminToken,
                Map.of("buildingId", buildingId, "roomNo", "101", "floor", 1,
                        "capacity", 3, "remark", "朝南"))));
        ResponseEntity<String> updatedRoom = exchange("/api/dorm/rooms/" + roomId,
                HttpMethod.GET, adminToken);
        assertEquals(3, data(updatedRoom).get("room").get("capacity").asInt());

        long bedId = createBed(roomId, "1");
        assertEquals(0, code(putJson("/api/dorm/beds/" + bedId, adminToken,
                Map.of("bedNo", "9"))));
        assertEquals("9", findBed(roomId, bedId).get("bedNo").asText());

        // 无在住时床位/房间/楼栋可启停用
        assertEquals(0, code(putJson("/api/dorm/beds/" + bedId + "/status?status=2",
                adminToken, Map.of())));
        assertEquals(2, findBed(roomId, bedId).get("status").asInt());
        assertEquals(0, code(putJson("/api/dorm/beds/" + bedId + "/status?status=0",
                adminToken, Map.of())));
        assertEquals(0, findBed(roomId, bedId).get("status").asInt());

        assertEquals(0, code(putJson("/api/dorm/rooms/" + roomId + "/status?status=0",
                adminToken, Map.of())));
        assertEquals(0, code(putJson("/api/dorm/rooms/" + roomId + "/status?status=1",
                adminToken, Map.of())));
        assertEquals(0, code(putJson("/api/dorm/buildings/" + buildingId + "/status?status=0",
                adminToken, Map.of())));
        assertEquals(0, code(putJson("/api/dorm/buildings/" + buildingId + "/status?status=1",
                adminToken, Map.of())));

        ResponseEntity<String> detail = exchange("/api/dorm/rooms/" + roomId,
                HttpMethod.GET, adminToken);
        assertEquals(0, code(detail), detail.getBody());
        assertEquals(1, data(detail).get("beds").size());
        assertEquals("9", data(detail).get("beds").get(0).get("bedNo").asText());
    }
}
