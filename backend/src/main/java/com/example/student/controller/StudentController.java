package com.example.student.controller;

import com.example.student.dto.StudentDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.ImportService;
import com.example.student.service.StudentService;
import com.example.student.util.ExcelUtil;
import com.example.student.vo.ImportResultVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import com.example.student.vo.StudentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.Map;

@Tag(name = "学生管理")
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private static final Logger log = LoggerFactory.getLogger(StudentController.class);

    private final StudentService studentService;
    private final ImportService importService;

    public StudentController(StudentService studentService, ImportService importService) {
        this.studentService = studentService;
        this.importService = importService;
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

    @Operation(summary = "学生本人档案")
    @GetMapping("/me")
    @RequireRole(UserContext.STUDENT)
    public Result<StudentVO> me() {
        return Result.ok(studentService.me());
    }

    @Operation(summary = "学生详情")
    @GetMapping("/{id}")
    public Result<StudentVO> detail(@PathVariable Long id) {
        return Result.ok(studentService.detail(id));
    }

    @Operation(summary = "新增学生（仅管理员）")
    @PostMapping
    @RequireRole(UserContext.ADMIN)
    public Result<StudentVO> create(@Valid @RequestBody StudentDTO dto) {
        return Result.ok(studentService.create(dto));
    }

    @Operation(summary = "修改学生（仅管理员）")
    @PutMapping("/{id}")
    @RequireRole(UserContext.ADMIN)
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

    @Operation(summary = "下载导入模板（.xlsx）")
    @GetMapping("/import/template")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public ResponseEntity<ByteArrayResource> importTemplate() {
        return ExcelUtil.xlsxResponse(importService.studentTemplate(), "学生导入模板.xlsx");
    }

    @Operation(summary = "Excel 批量导入学生（正确行入库、错误行反馈）")
    @PostMapping("/import")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<ImportResultVO> importStudents(@RequestParam("file") MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".xlsx")) {
            return Result.fail(400, "仅支持 .xlsx 文件");
        }
        ImportResultVO result = importService.importStudents(file.getInputStream());
        log.info("Student import by {}: total={} success={} failed={}", UserContext.getUserId(),
                result.total(), result.success(), result.failed());
        return Result.ok(result);
    }

    @Operation(summary = "导出学生名单（.xlsx，与列表同筛选）")
    @GetMapping("/export")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public ResponseEntity<ByteArrayResource> export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long clazzId,
            @RequestParam(required = false) Integer status) {
        List<StudentVO> data = studentService.exportData(keyword, clazzId, status);
        String[] headers = {"学号", "姓名", "性别", "出生日期", "班级", "手机号", "邮箱",
                "入学日期", "学籍状态", "地址"};
        List<String[]> rows = data.stream()
                .map(vo -> new String[]{
                        vo.studentNo(),
                        vo.name(),
                        label(vo.gender(), Map.of(1, "男", 2, "女")),
                        str(vo.birthday()),
                        vo.clazzName(),
                        vo.phone(),
                        vo.email(),
                        str(vo.enrollmentDate()),
                        label(vo.status(), Map.of(1, "在读", 2, "休学", 3, "毕业", 4, "退学")),
                        vo.address()})
                .toList();
        return ExcelUtil.xlsxResponse(ExcelUtil.export(headers, rows), "学生名单.xlsx");
    }

    private static String str(Object value) {
        return value == null ? "" : value.toString();
    }

    private static String label(Integer value, Map<Integer, String> labels) {
        return value == null ? "" : labels.getOrDefault(value, "");
    }
}
