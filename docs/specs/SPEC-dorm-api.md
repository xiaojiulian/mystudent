---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/java/com/example/student/controller/Dorm*.java · dto/Dorm*.java · vo/Dorm*.java
scope: /api/dorm/** 共 30 个接口的参数、返回、权限与错误码
verified-at: 2026-12-17
verified-by: human-review-gate
---

# SPEC：宿舍接口清单 `/api/dorm/**`

本轮新增 **30 个接口**：楼栋 7 + 房间 8（含床位列表）+ 床位 4 + 分配 / 学生 / 历史 6 + 调宿 5。

## 1. 通用约定

| 项 | 约定 |
| --- | --- |
| 前缀 | `/api/dorm/**` |
| 权限 | 5 个 Controller 均为**类级** `@RequireRole(ADMIN)`；TEACHER / STUDENT 返回 body `code=403` |
| 响应 | `{code, message, data}`；`code=0` 成功 |
| 业务错误 | 400 参数 / 格式；403 越权；404 不存在；409 业务规则拒绝 |
| HTTP 状态 | 业务错误默认 HTTP 200，**以 body `code` 为准**（沿用 `GlobalExceptionHandler`） |
| 分页 | `page` 默认 1；`size` 默认 10，上限 100（超限由 MyBatis-Plus 压到 100） |
| 时间 | 请求 / 响应 `yyyy-MM-dd HH:mm:ss`；入住 / 退宿 / 审批时间由服务端生成 |
| 排序 | 住宿记录按入住时间倒序；调宿待审批优先；楼栋按编号升序；床位按自然序 |
| Swagger | 每个 Controller `@Tag(name="宿舍管理-…", description="仅 ADMIN 可访问")`，方法 `@Operation` |

## 2. 楼栋 `/api/dorm/buildings`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/buildings` | `page,size,keyword,gender,status` | `PageResult<DormBuildingVO>` | keyword 匹配编号 / 名称；编号升序 |
| GET | `/api/dorm/buildings/options` | `gender`（可选 1/2） | `List<OptionVO>` | 仅启用楼栋；可按性别过滤 |
| GET | `/api/dorm/buildings/{id}` | — | `DormBuildingVO` | 不存在 404 |
| POST | `/api/dorm/buildings` | `DormBuildingDTO` | `DormBuildingVO` | 编号重复 409；新楼栋默认启用 |
| PUT | `/api/dorm/buildings/{id}` | `DormBuildingDTO` | `DormBuildingVO` | 有房间时性别不可改；层数不得小于已有房间楼层 |
| PUT | `/api/dorm/buildings/{id}/status` | `status`（query，0/1） | `Void` | 停用前该楼栋无在住学生，否则 409 |
| DELETE | `/api/dorm/buildings/{id}` | — | `Void` | 存在未删除房间 → 409；逻辑删除 |

`DormBuildingDTO`：`buildingNo`（必填 ≤30）、`name`（必填 ≤50）、
`gender`（必填 1/2）、`floors`（必填 ≥1）、`remark`（≤200）。

## 3. 房间与床位

### 3.1 房间 `/api/dorm/rooms`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/rooms` | `page,size,buildingId,floor,status,keyword` | `PageResult<DormRoomVO>` | keyword 匹配房号；含床位数 / 已住数 |
| GET | `/api/dorm/rooms/options` | `buildingId`（必填）、`onlyAvailable=false` | `List<OptionVO>` | 仅启用房间；`onlyAvailable=true` 时只保留存在空闲床位的房间 |
| GET | `/api/dorm/rooms/{id}` | — | `DormRoomDetailVO` | 房间信息 + 床位网格（含住客） |
| GET | `/api/dorm/rooms/{roomId}/beds` | `onlyFree=false` | `List<DormBedVO>` | 床位列表；`onlyFree=true` 只返回空闲 |
| POST | `/api/dorm/rooms` | `DormRoomDTO` | `DormRoomVO` | 房号同楼栋唯一；楼层 ≤ 楼栋层数；性别取楼栋 |
| PUT | `/api/dorm/rooms/{id}` | `DormRoomDTO` | `DormRoomVO` | 楼栋不可变；容量 ≥ 已住数；房号唯一 |
| PUT | `/api/dorm/rooms/{id}/status` | `status`（query，0/1/2） | `Void` | 非启用前无在住学生，否则 409 |
| DELETE | `/api/dorm/rooms/{id}` | — | `Void` | 存在未删除床位 → 409；逻辑删除 |

`DormRoomDTO`：`buildingId`（必填）、`roomNo`（必填 ≤20）、`floor`（必填 ≥1）、
`capacity`（必填 ≥1）、`remark`（≤200）。DTO 不含 `gender`，由楼栋继承。

### 3.2 床位 `/api/dorm/beds`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/dorm/beds` | `DormBedCreateDTO` | `DormBedVO` | 床号同房间唯一；未删除床位数 < 容量，否则 409 |
| PUT | `/api/dorm/beds/{id}` | `DormBedUpdateDTO` | `DormBedVO` | 仅改床号；已占用床位 → 409 |
| PUT | `/api/dorm/beds/{id}/status` | `status`（query，0/2） | `Void` | 传 1 → 400；有在住学生 → 409 |
| DELETE | `/api/dorm/beds/{id}` | — | `Void` | 有在住学生 → 409；逻辑删除 |

`DormBedCreateDTO`：`roomId`（必填）、`bedNo`（必填 ≤10）。
`DormBedUpdateDTO`：`bedNo`（必填 ≤10）。

## 4. 学生检索、分配与历史

> 以下 6 个接口同属 `DormAssignmentController`（类级 `/api/dorm`）。
> 班级下拉复用既有 `GET /api/classes/options`（ADMIN 可访问）。

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/students/available` | `page,size,keyword,clazzId,onlyUnassigned=true` | `PageResult<DormStudentAssignVO>` | 仅 `student.status=1`；keyword 匹配学号 / 姓名 |
| GET | `/api/dorm/students/in-residence` | `keyword` | `List<DormInResidenceOptionVO>` | keyword 为空返回 `[]`；匹配学号 / 姓名 / 班级；最多 20 条 |
| GET | `/api/dorm/students/{studentId}/history` | — | `DormStudentHistoryVO` | 住宿记录 + 调宿申请；已逻辑删除学生仍返回 |
| GET | `/api/dorm/assignments` | `page,size,studentKeyword,buildingId,roomId,status` | `PageResult<DormAssignmentVO>` | `status=1` 实时口径；2/3 或不传为历史口径 |
| POST | `/api/dorm/assignments` | `DormAssignmentDTO` | `DormAssignmentVO` | 分配；校验、锁与事务见 FLOW |
| POST | `/api/dorm/assignments/{id}/checkout` | — | `Void` | 仅 `status=1` 可退宿；释放床位、自动撤销待审批调宿 |

`DormAssignmentDTO`：`studentId`（必填）、`bedId`（必填）。
`room_id` / `building_id` 由床位推导，客户端不传。

## 5. 调宿 `/api/dorm/transfers`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/transfers` | `page,size,status,studentKeyword,studentId` | `PageResult<DormTransferVO>` | 待审批优先，再按申请时间倒序 |
| POST | `/api/dorm/transfers` | `DormTransferCreateDTO` | `DormTransferVO` | 发起；`from_bed_id` 服务端推导；目标床位不预占 |
| POST | `/api/dorm/transfers/{id}/approve` | `DormTransferDecisionDTO`（remark 选填） | `Void` | 通过；全部副作用同一事务 |
| POST | `/api/dorm/transfers/{id}/reject` | `DormTransferDecisionDTO`（remark 必填） | `Void` | 驳回；不改床位 |
| POST | `/api/dorm/transfers/{id}/cancel` | — | `Void` | 仅待审批可撤销 |

`DormTransferCreateDTO`：`studentId`（必填）、`toBedId`（必填）、
`reason`（必填 ≤200）。`DormTransferDecisionDTO`：`remark`（≤200）。

## 6. 主要 VO 字段

| VO | 字段 |
| --- | --- |
| `DormBuildingVO` | `id, buildingNo, name, gender, genderLabel, floors, status, statusLabel, remark, createdAt` |
| `DormRoomVO` | `id, buildingId, buildingNo, buildingName, roomNo, floor, capacity, bedCount, occupiedCount, gender, genderLabel, status, statusLabel, remark, createdAt` |
| `DormRoomDetailVO` | `room: DormRoomVO, beds: List<DormBedVO>` |
| `DormBedVO` | `id, roomId, bedNo, status, statusLabel, assignmentId, studentId, studentNo, studentName, clazzName, checkInAt` |
| `DormAssignmentVO` | `id, studentId, studentNo, studentName, gender, genderLabel, clazzId, clazzName, buildingId, buildingNo, buildingName, roomId, roomNo, bedId, bedNo, bedLabel, checkInAt, checkOutAt, status, statusLabel, operatorName, studentDeleted, createdAt` |
| `DormStudentAssignVO` | `studentId, studentNo, studentName, gender, genderLabel, clazzId, clazzName, studentStatus, studentStatusLabel, assigned, assignmentId, bedId, buildingNo, roomNo, bedNo, bedLabel` |
| `DormInResidenceOptionVO` | `studentId, studentNo, studentName, clazzName, gender, bedId, bedLabel` |
| `DormTransferVO` | `id, studentId, studentNo, studentName, clazzName, fromBedId, fromBedLabel, toBedId, toBedLabel, reason, status, statusLabel, applicantId, applicantName, createdAt, approverId, approverName, approveRemark, approvedAt` |
| `DormStudentHistoryVO` | `studentId, studentNo, studentName, gender, genderLabel, clazzName, studentStatus, studentStatusLabel, studentDeleted, assignments, transfers` |

约定：

- `bedLabel` = `楼栋编号-房号-床号`，如 `B01-101-1`。
- 空闲 / 维修床位的住客字段（`assignmentId/studentId/...`）为 `null`。
- `studentDeleted` 为 `true` 时前端标注「（已删除）」。

## 7. 错误码与文案（实现可逐条核对）

| code | 场景 | message |
| --- | --- | --- |
| 400 | 参数 / 长度 / 枚举非法 | Bean Validation 文案，如「楼栋编号不能为空」「调宿原因不能超过 200 字」 |
| 400 | 床位状态传 1 | 床位占用状态由分配流程维护 |
| 400 | 驳回未填意见 | 请填写驳回意见 |
| 400 | 楼栋 / 房间状态取值非法 | 楼栋状态取值不合法 / 房间状态取值不合法 |
| 403 | 非 ADMIN | 无权执行该操作 |
| 404 | 楼栋不存在 | 楼栋不存在 |
| 404 | 房间不存在 | 房间不存在 |
| 404 | 床位不存在 | 床位不存在 |
| 404 | 学生不存在 | 学生不存在 |
| 404 | 住宿记录不存在 | 住宿记录不存在 |
| 404 | 调宿申请不存在 | 调宿申请不存在 |
| 409 | 楼栋编号重复 | 楼栋编号已存在 |
| 409 | 房号同楼栋重复 | 该楼栋下房号已存在 |
| 409 | 床号同房间重复 | 该房间内床位号已存在 |
| 409 | 容量小于已住 | 容量不能小于当前已住人数 |
| 409 | 床位数达容量 | 床位数量已达房间容量 |
| 409 | 有房间时改楼栋性别 | 该楼栋下已有房间，不能修改楼栋性别 |
| 409 | 层数小于房间楼层 | 楼栋层数不能小于已有房间的楼层 |
| 409 | 楼层超出楼栋 | 楼层超出楼栋层数 |
| 409 | 房间改楼栋 | 房间所属楼栋不可变更 |
| 409 | 删除有房间的楼栋 | 该楼栋下仍有房间，无法删除 |
| 409 | 删除有床位的房间 | 该房间下仍有床位，无法删除 |
| 409 | 停用有在住的楼栋 | 该楼栋仍有在住学生，无法停用 |
| 409 | 停用 / 维修 / 删除有在住的房间 | 该房间仍有在住学生，无法停用或删除 |
| 409 | 停用 / 删除有在住的床位 | 该床位仍有在住学生，无法停用或删除 |
| 409 | 已占用床位改号 | 床位已占用，不可修改床号 |
| 409 | 学生非在读（分配） | 仅在读学生可分配宿舍 |
| 409 | 学生已有在住 | 该学生已有在住床位 |
| 409 | 性别不匹配 | 学生性别与房间性别不一致 |
| 409 | 房间已满 | 该房间床位已满 |
| 409 | 床位已占用 | 该床位已占用 |
| 409 | 床位维修 | 该床位维修停用中 |
| 409 | 房间停用 / 维修 | 该房间已停用或维修中 |
| 409 | 楼栋停用 | 该楼栋已停用 |
| 409 | 退宿非在住 | 该住宿记录不在住，无法退宿 |
| 409 | 调宿无在住 | 该学生当前无在住床位 |
| 409 | 调宿目标同当前 | 目标床位与当前床位相同 |
| 409 | 已有待审批 | 该学生已有待审批的调宿申请 |
| 409 | 重复处理 | 该申请已处理 |
| 409 | 审批时目标不可用 | 目标床位已被占用或不可用，请重新选择 |
| 409 | 调宿发起时学生非在读 | 学生当前非在读状态，无法调宿 |
| 409 | 住宿记录已变化 | 学生当前住宿记录已变化，请重新发起申请 |
| 409 | 删除在住学生 | 该学生仍在住，请先办理退宿 |
| 409 | 唯一索引兜底 | 数据已存在或与现有记录冲突 |

## 8. 与既有接口的唯一交叉改动

`DELETE /api/students/{id}` 新增前置校验：先锁定 `student` 行，若存在
`deleted=0 AND status=1` 的住宿记录，返回 409「该学生仍在住，请先办理退宿」且不执行删除。
请求 / 响应结构、路径与删除语义（逻辑删除）不变。只允许存在历史住宿记录的学生被删除。
实现：`StudentServiceImpl#delete`。

## 9. 相关

- 数据模型：[SPEC-dorm-data.md](SPEC-dorm-data.md)
- 页面：[SPEC-dorm-pages.md](SPEC-dorm-pages.md)
- 流程：[FLOW-dorm-assignment.md](../flows/FLOW-dorm-assignment.md)、[FLOW-dorm-transfer.md](../flows/FLOW-dorm-transfer.md)
- 鉴权总览：[SPEC-auth.md](SPEC-auth.md)
