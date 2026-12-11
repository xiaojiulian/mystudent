package com.example.student.controller;

import com.example.student.dto.AccountDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.AccountService;
import com.example.student.vo.AccountVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "账号管理")
@RestController
@RequestMapping("/api/accounts")
@RequireRole(UserContext.ADMIN)
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @Operation(summary = "账号分页查询")
    @GetMapping
    public Result<PageResult<AccountVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Integer status) {
        return Result.ok(accountService.pageQuery(page, size, keyword, role, status));
    }

    @Operation(summary = "创建账号")
    @PostMapping
    public Result<AccountVO> create(@Valid @RequestBody AccountDTO dto) {
        return Result.ok(accountService.create(dto));
    }

    @Operation(summary = "修改账号")
    @PutMapping("/{id}")
    public Result<AccountVO> update(@PathVariable Long id, @Valid @RequestBody AccountDTO dto) {
        return Result.ok(accountService.update(id, dto));
    }

    @Operation(summary = "启用 / 停用账号")
    @PutMapping("/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestParam Integer status) {
        accountService.setStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "重置密码")
    @PostMapping("/{id}/reset-password")
    public Result<Void> resetPassword(@PathVariable Long id, @RequestParam String newPassword) {
        accountService.resetPassword(id, newPassword);
        return Result.ok();
    }
}
