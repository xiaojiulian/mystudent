package com.example.student.controller;

import com.example.student.dto.ClazzAssignDTO;
import com.example.student.dto.ClazzDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.ClazzService;
import com.example.student.vo.ClazzVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import com.example.student.vo.StudentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "班级管理")
@RestController
@RequestMapping("/api/classes")
public class ClazzController {

    private final ClazzService clazzService;

    public ClazzController(ClazzService clazzService) {
        this.clazzService = clazzService;
    }

    @Operation(summary = "分页查询班级")
    @GetMapping
    public Result<PageResult<ClazzVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer grade) {
        return Result.ok(clazzService.pageQuery(page, size, keyword, grade));
    }

    @Operation(summary = "班级下拉选项")
    @GetMapping("/options")
    public Result<List<OptionVO>> options() {
        return Result.ok(clazzService.options());
    }

    @Operation(summary = "班级详情")
    @GetMapping("/{id}")
    public Result<ClazzVO> detail(@PathVariable Long id) {
        return Result.ok(clazzService.detail(id));
    }

    @Operation(summary = "新增班级（仅管理员）")
    @PostMapping
    @RequireRole(UserContext.ADMIN)
    public Result<ClazzVO> create(@Valid @RequestBody ClazzDTO dto) {
        return Result.ok(clazzService.create(dto));
    }

    @Operation(summary = "修改班级（仅管理员）")
    @PutMapping("/{id}")
    @RequireRole(UserContext.ADMIN)
    public Result<ClazzVO> update(@PathVariable Long id, @Valid @RequestBody ClazzDTO dto) {
        return Result.ok(clazzService.update(id, dto));
    }

    @Operation(summary = "删除班级（仅管理员）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        UserContext.requireAdmin();
        clazzService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "分班 / 调班（仅管理员）")
    @PostMapping("/{id}/assign")
    public Result<Integer> assign(@PathVariable Long id, @Valid @RequestBody ClazzAssignDTO dto) {
        UserContext.requireAdmin();
        return Result.ok(clazzService.assign(id, dto.studentIds()));
    }

    @Operation(summary = "班级学生名单")
    @GetMapping("/{id}/students")
    public Result<List<StudentVO>> students(@PathVariable Long id) {
        return Result.ok(clazzService.students(id));
    }
}
