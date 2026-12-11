package com.example.student.controller;

import com.example.student.dto.EnrollmentDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.EnrollmentService;
import com.example.student.vo.EnrollmentVO;
import com.example.student.vo.EnrollableCourseVO;
import com.example.student.vo.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "选课管理")
@RestController
@RequestMapping("/api/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @Operation(summary = "学生可选课程（含不可选原因）")
    @GetMapping("/available")
    @RequireRole(UserContext.STUDENT)
    public Result<List<EnrollableCourseVO>> available() {
        return Result.ok(enrollmentService.available());
    }

    @Operation(summary = "选课")
    @PostMapping
    @RequireRole(UserContext.STUDENT)
    public Result<EnrollmentVO> enroll(@Valid @RequestBody EnrollmentDTO dto) {
        return Result.ok(enrollmentService.enroll(dto.courseId()));
    }

    @Operation(summary = "退课")
    @DeleteMapping("/{id}")
    @RequireRole(UserContext.STUDENT)
    public Result<Void> drop(@PathVariable Long id) {
        enrollmentService.drop(id);
        return Result.ok();
    }
}
