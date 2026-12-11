package com.example.student.controller;

import com.example.student.dto.ScoreDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.ImportService;
import com.example.student.service.ScoreService;
import com.example.student.util.ExcelUtil;
import com.example.student.vo.ImportResultVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import com.example.student.vo.ScoreLogVO;
import com.example.student.vo.ScoreReportVO;
import com.example.student.vo.ScoreStatsVO;
import com.example.student.vo.ScoreVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Tag(name = "成绩管理")
@RestController
@RequestMapping("/api/scores")
public class ScoreController {

    private final ScoreService scoreService;
    private final ImportService importService;

    public ScoreController(ScoreService scoreService, ImportService importService) {
        this.scoreService = scoreService;
        this.importService = importService;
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

    @Operation(summary = "学生本人成绩与 GPA")
    @GetMapping("/me")
    @RequireRole(UserContext.STUDENT)
    public Result<ScoreReportVO> me() {
        return Result.ok(scoreService.me());
    }

    @Operation(summary = "成绩统计（均分 / 及格率 / 分段 / 排名）")
    @GetMapping("/stats")
    public Result<ScoreStatsVO> stats(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long clazzId,
            @RequestParam(required = false) String examTerm) {
        return Result.ok(scoreService.stats(courseId, clazzId, examTerm));
    }

    @Operation(summary = "成绩变更留痕")
    @GetMapping("/{id}/logs")
    public Result<List<ScoreLogVO>> logs(@PathVariable Long id) {
        return Result.ok(scoreService.logs(id));
    }

    @Operation(summary = "录入成绩")
    @PostMapping
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<ScoreVO> create(@Valid @RequestBody ScoreDTO dto) {
        return Result.ok(scoreService.create(dto));
    }

    @Operation(summary = "修改成绩")
    @PutMapping("/{id}")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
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

    @Operation(summary = "下载成绩导入模板（.xlsx）")
    @GetMapping("/import/template")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public ResponseEntity<ByteArrayResource> importTemplate() {
        return ExcelUtil.xlsxResponse(importService.scoreTemplate(), "成绩导入模板.xlsx");
    }

    @Operation(summary = "Excel 批量导入成绩")
    @PostMapping("/import")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<ImportResultVO> importScores(@RequestParam("file") MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".xlsx")) {
            return Result.fail(400, "仅支持 .xlsx 文件");
        }
        return Result.ok(importService.importScores(file.getInputStream()));
    }
}
