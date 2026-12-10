package com.example.student.controller;

import com.example.student.dto.ScoreDTO;
import com.example.student.security.UserContext;
import com.example.student.service.ScoreService;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import com.example.student.vo.ScoreVO;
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

@Tag(name = "成绩管理")
@RestController
@RequestMapping("/api/scores")
public class ScoreController {

    private final ScoreService scoreService;

    public ScoreController(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    @Operation(summary = "分页查询成绩")
    @GetMapping
    public Result<PageResult<ScoreVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String examTerm,
            @RequestParam(required = false) Long clazzId) {
        return Result.ok(scoreService.pageQuery(page, size, keyword, courseId, examTerm, clazzId));
    }

    @Operation(summary = "学期列表")
    @GetMapping("/terms")
    public Result<List<String>> terms() {
        return Result.ok(scoreService.terms());
    }

    @Operation(summary = "学生成绩单")
    @GetMapping("/student/{studentId}")
    public Result<List<ScoreVO>> byStudent(@PathVariable Long studentId) {
        return Result.ok(scoreService.byStudent(studentId));
    }

    @Operation(summary = "录入成绩")
    @PostMapping
    public Result<ScoreVO> create(@Valid @RequestBody ScoreDTO dto) {
        return Result.ok(scoreService.create(dto));
    }

    @Operation(summary = "修改成绩")
    @PutMapping("/{id}")
    public Result<ScoreVO> update(@PathVariable Long id, @Valid @RequestBody ScoreDTO dto) {
        return Result.ok(scoreService.update(id, dto));
    }

    @Operation(summary = "删除成绩（仅管理员）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        UserContext.requireAdmin();
        scoreService.delete(id);
        return Result.ok();
    }
}
