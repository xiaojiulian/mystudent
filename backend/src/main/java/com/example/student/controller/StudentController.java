package com.example.student.controller;

import com.example.student.dto.StudentDTO;
import com.example.student.security.UserContext;
import com.example.student.service.StudentService;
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

@Tag(name = "学生管理")
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @Operation(summary = "分页查询学生")
    @GetMapping
    public Result<PageResult<StudentVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long clazzId,
            @RequestParam(required = false) Integer status) {
        return Result.ok(studentService.pageQuery(page, size, keyword, clazzId, status));
    }

    @Operation(summary = "学生下拉选项")
    @GetMapping("/options")
    public Result<List<OptionVO>> options(@RequestParam(required = false) String keyword) {
        return Result.ok(studentService.options(keyword));
    }

    @Operation(summary = "学生详情")
    @GetMapping("/{id}")
    public Result<StudentVO> detail(@PathVariable Long id) {
        return Result.ok(studentService.detail(id));
    }

    @Operation(summary = "新增学生")
    @PostMapping
    public Result<StudentVO> create(@Valid @RequestBody StudentDTO dto) {
        return Result.ok(studentService.create(dto));
    }

    @Operation(summary = "修改学生")
    @PutMapping("/{id}")
    public Result<StudentVO> update(@PathVariable Long id, @Valid @RequestBody StudentDTO dto) {
        return Result.ok(studentService.update(id, dto));
    }

    @Operation(summary = "删除学生（仅管理员）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        UserContext.requireAdmin();
        studentService.delete(id);
        return Result.ok();
    }
}
