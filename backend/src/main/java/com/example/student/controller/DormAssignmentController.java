package com.example.student.controller;

import com.example.student.dto.DormAssignmentDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.DormAssignmentService;
import com.example.student.vo.DormAssignmentVO;
import com.example.student.vo.DormInResidenceOptionVO;
import com.example.student.vo.DormStudentAssignVO;
import com.example.student.vo.DormStudentHistoryVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "宿舍管理-分配", description = "仅 ADMIN 可访问")
@RestController
@RequestMapping("/api/dorm")
@RequireRole(UserContext.ADMIN)
public class DormAssignmentController {

    private final DormAssignmentService assignmentService;

    public DormAssignmentController(DormAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @Operation(summary = "可分配学生分页（仅在读；可仅看未分配）")
    @GetMapping("/students/available")
    public Result<PageResult<DormStudentAssignVO>> available(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long clazzId,
            @RequestParam(defaultValue = "true") boolean onlyUnassigned) {
        return Result.ok(assignmentService.pageAvailableStudents(page, size, keyword, clazzId, onlyUnassigned));
    }

    @Operation(summary = "在住学生下拉（keyword 必填，最多 20 条）")
    @GetMapping("/students/in-residence")
    public Result<List<DormInResidenceOptionVO>> inResidence(
            @RequestParam(required = false) String keyword) {
        return Result.ok(assignmentService.inResidenceStudents(keyword));
    }

    @Operation(summary = "学生宿舍历史（住宿记录 + 调宿申请）")
    @GetMapping("/students/{studentId}/history")
    public Result<DormStudentHistoryVO> history(@PathVariable Long studentId) {
        return Result.ok(assignmentService.studentHistory(studentId));
    }

    @Operation(summary = "住宿记录分页（在住/历史）")
    @GetMapping("/assignments")
    public Result<PageResult<DormAssignmentVO>> pageAssignments(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String studentKeyword,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) Integer status) {
        return Result.ok(assignmentService.pageAssignments(page, size, studentKeyword,
                buildingId, roomId, status));
    }

    @Operation(summary = "分配宿舍（写入在住记录并占用床位）")
    @PostMapping("/assignments")
    public Result<DormAssignmentVO> assign(@Valid @RequestBody DormAssignmentDTO dto) {
        return Result.ok(assignmentService.assign(dto));
    }

    @Operation(summary = "办理退宿（释放床位）")
    @PostMapping("/assignments/{id}/checkout")
    public Result<Void> checkout(@PathVariable Long id) {
        assignmentService.checkout(id);
        return Result.ok();
    }
}
