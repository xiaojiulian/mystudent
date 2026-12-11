package com.example.student.controller;

import com.example.student.dto.LeaveDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.LeaveService;
import com.example.student.vo.LeaveVO;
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

@Tag(name = "请假管理")
@RestController
@RequestMapping("/api/leaves")
public class LeaveController {

    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @Operation(summary = "提交请假申请")
    @PostMapping
    @RequireRole(UserContext.STUDENT)
    public Result<LeaveVO> submit(@Valid @RequestBody LeaveDTO dto) {
        return Result.ok(leaveService.submit(dto));
    }

    @Operation(summary = "我的请假申请")
    @GetMapping("/me")
    @RequireRole(UserContext.STUDENT)
    public Result<List<LeaveVO>> mine() {
        return Result.ok(leaveService.mine());
    }

    @Operation(summary = "撤销请假申请")
    @PostMapping("/{id}/cancel")
    @RequireRole(UserContext.STUDENT)
    public Result<Void> cancel(@PathVariable Long id) {
        leaveService.cancel(id);
        return Result.ok();
    }

    @Operation(summary = "请假列表（审批）")
    @GetMapping
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<PageResult<LeaveVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) Long clazzId) {
        return Result.ok(leaveService.pageQuery(page, size, status, studentId, clazzId));
    }

    @Operation(summary = "审批通过")
    @PostMapping("/{id}/approve")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<Void> approve(@PathVariable Long id, @RequestParam(required = false) String remark) {
        leaveService.approve(id, remark);
        return Result.ok();
    }

    @Operation(summary = "审批驳回")
    @PostMapping("/{id}/reject")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<Void> reject(@PathVariable Long id, @RequestParam(required = false) String remark) {
        leaveService.reject(id, remark);
        return Result.ok();
    }
}
