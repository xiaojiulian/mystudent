package com.example.student.controller;

import com.example.student.dto.CourseDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.CourseService;
import com.example.student.service.EnrollmentService;
import com.example.student.vo.CourseVO;
import com.example.student.vo.EnrollmentVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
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

@Tag(name = "课程管理")
@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseService courseService;
    private final EnrollmentService enrollmentService;

    public CourseController(CourseService courseService, EnrollmentService enrollmentService) {
        this.courseService = courseService;
        this.enrollmentService = enrollmentService;
    }

    @Operation(summary = "分页查询课程")
    @GetMapping
    public Result<PageResult<CourseVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String semester,
            @RequestParam(required = false) Long teacherId,
            @RequestParam(required = false) Integer courseType) {
        return Result.ok(courseService.pageQuery(page, size, keyword, semester, teacherId, courseType));
    }

    @Operation(summary = "课程下拉选项")
    @GetMapping("/options")
    public Result<List<OptionVO>> options() {
        return Result.ok(courseService.options());
    }

    @Operation(summary = "课程详情")
    @GetMapping("/{id}")
    public Result<CourseVO> detail(@PathVariable Long id) {
        return Result.ok(courseService.detail(id));
    }

    @Operation(summary = "新增课程（仅管理员）")
    @PostMapping
    @RequireRole(UserContext.ADMIN)
    public Result<CourseVO> create(@Valid @RequestBody CourseDTO dto) {
        return Result.ok(courseService.create(dto));
    }

    @Operation(summary = "修改课程（仅管理员）")
    @PutMapping("/{id}")
    @RequireRole(UserContext.ADMIN)
    public Result<CourseVO> update(@PathVariable Long id, @Valid @RequestBody CourseDTO dto) {
        return Result.ok(courseService.update(id, dto));
    }

    @Operation(summary = "删除课程（仅管理员）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        UserContext.requireAdmin();
        courseService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "课程选课名单（管理员 / 所授教师）")
    @GetMapping("/{id}/enrollments")
    public Result<List<EnrollmentVO>> enrollments(@PathVariable Long id) {
        return Result.ok(enrollmentService.courseEnrollments(id));
    }
}
