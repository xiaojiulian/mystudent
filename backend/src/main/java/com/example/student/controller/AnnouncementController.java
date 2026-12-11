package com.example.student.controller;

import com.example.student.dto.AnnouncementDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.AnnouncementService;
import com.example.student.vo.AnnouncementVO;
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

@Tag(name = "通知公告")
@RestController
@RequestMapping("/api/announcements")
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @Operation(summary = "公告分页查询")
    @GetMapping
    public Result<PageResult<AnnouncementVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return Result.ok(announcementService.pageQuery(page, size, keyword, status));
    }

    @Operation(summary = "公告详情")
    @GetMapping("/{id}")
    public Result<AnnouncementVO> detail(@PathVariable Long id) {
        return Result.ok(announcementService.detail(id));
    }

    @Operation(summary = "发布公告")
    @PostMapping
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<AnnouncementVO> create(@Valid @RequestBody AnnouncementDTO dto) {
        return Result.ok(announcementService.create(dto));
    }

    @Operation(summary = "修改公告")
    @PutMapping("/{id}")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<AnnouncementVO> update(@PathVariable Long id, @Valid @RequestBody AnnouncementDTO dto) {
        return Result.ok(announcementService.update(id, dto));
    }

    @Operation(summary = "撤回公告")
    @PostMapping("/{id}/retract")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<Void> retract(@PathVariable Long id) {
        announcementService.retract(id);
        return Result.ok();
    }

    @Operation(summary = "标记已读")
    @PostMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        announcementService.markRead(id);
        return Result.ok();
    }

    @Operation(summary = "已读统计")
    @GetMapping("/{id}/reads")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<AnnouncementVO> reads(@PathVariable Long id) {
        return Result.ok(announcementService.readStats(id));
    }
}
