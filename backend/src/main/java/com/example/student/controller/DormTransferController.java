package com.example.student.controller;

import com.example.student.dto.DormTransferCreateDTO;
import com.example.student.dto.DormTransferDecisionDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.DormTransferService;
import com.example.student.vo.DormTransferVO;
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

@Tag(name = "宿舍管理-调宿", description = "仅 ADMIN 可访问")
@RestController
@RequestMapping("/api/dorm/transfers")
@RequireRole(UserContext.ADMIN)
public class DormTransferController {

    private final DormTransferService transferService;

    public DormTransferController(DormTransferService transferService) {
        this.transferService = transferService;
    }

    @Operation(summary = "调宿申请分页（待审批优先）")
    @GetMapping
    public Result<PageResult<DormTransferVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String studentKeyword,
            @RequestParam(required = false) Long studentId) {
        return Result.ok(transferService.pageQuery(page, size, status, studentKeyword, studentId));
    }

    @Operation(summary = "发起调宿申请")
    @PostMapping
    public Result<DormTransferVO> create(@Valid @RequestBody DormTransferCreateDTO dto) {
        return Result.ok(transferService.create(dto));
    }

    @Operation(summary = "审批通过（原床位释放、新床位占用）")
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id,
                                @RequestBody(required = false) DormTransferDecisionDTO dto) {
        transferService.approve(id, dto);
        return Result.ok();
    }

    @Operation(summary = "审批驳回（意见必填，不改床位）")
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id,
                               @RequestBody(required = false) DormTransferDecisionDTO dto) {
        transferService.reject(id, dto);
        return Result.ok();
    }

    @Operation(summary = "撤销申请（仅待审批可撤销）")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        transferService.cancel(id);
        return Result.ok();
    }
}
