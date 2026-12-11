package com.example.student.controller;

import com.example.student.dto.TeacherDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.TeacherService;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import com.example.student.vo.TeacherVO;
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

@Tag(name = "教师管理")
@RestController
@RequestMapping("/api/teachers")
public class TeacherController {

    private final TeacherService teacherService;

    public TeacherController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    @Operation(summary = "分页查询教师")
    @GetMapping
    public Result<PageResult<TeacherVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String department) {
        return Result.ok(teacherService.pageQuery(page, size, keyword, department));
    }

    @Operation(summary = "教师下拉选项")
    @GetMapping("/options")
    public Result<List<OptionVO>> options() {
        return Result.ok(teacherService.options());
    }

    @Operation(summary = "教师详情")
    @GetMapping("/{id}")
    public Result<TeacherVO> detail(@PathVariable Long id) {
        return Result.ok(teacherService.detail(id));
    }

    @Operation(summary = "新增教师（仅管理员）")
    @PostMapping
    @RequireRole(UserContext.ADMIN)
    public Result<TeacherVO> create(@Valid @RequestBody TeacherDTO dto) {
        return Result.ok(teacherService.create(dto));
    }

    @Operation(summary = "修改教师（仅管理员）")
    @PutMapping("/{id}")
    @RequireRole(UserContext.ADMIN)
    public Result<TeacherVO> update(@PathVariable Long id, @Valid @RequestBody TeacherDTO dto) {
        return Result.ok(teacherService.update(id, dto));
    }

    @Operation(summary = "删除教师（仅管理员）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        UserContext.requireAdmin();
        teacherService.delete(id);
        return Result.ok();
    }
}
