package com.example.student.controller;

import com.example.student.dto.DormBuildingDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.DormBuildingService;
import com.example.student.vo.DormBuildingVO;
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

@Tag(name = "宿舍管理-楼栋", description = "仅 ADMIN 可访问")
@RestController
@RequestMapping("/api/dorm/buildings")
@RequireRole(UserContext.ADMIN)
public class DormBuildingController {

    private final DormBuildingService buildingService;

    public DormBuildingController(DormBuildingService buildingService) {
        this.buildingService = buildingService;
    }

    @Operation(summary = "楼栋分页列表")
    @GetMapping
    public Result<PageResult<DormBuildingVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer gender,
            @RequestParam(required = false) Integer status) {
        return Result.ok(buildingService.pageQuery(page, size, keyword, gender, status));
    }

    @Operation(summary = "楼栋下拉（仅启用；可按性别过滤）")
    @GetMapping("/options")
    public Result<List<OptionVO>> options(@RequestParam(required = false) Integer gender) {
        return Result.ok(buildingService.options(gender));
    }

    @Operation(summary = "楼栋详情")
    @GetMapping("/{id}")
    public Result<DormBuildingVO> detail(@PathVariable Long id) {
        return Result.ok(buildingService.detail(id));
    }

    @Operation(summary = "新增楼栋")
    @PostMapping
    public Result<DormBuildingVO> create(@Valid @RequestBody DormBuildingDTO dto) {
        return Result.ok(buildingService.create(dto));
    }

    @Operation(summary = "修改楼栋")
    @PutMapping("/{id}")
    public Result<DormBuildingVO> update(@PathVariable Long id,
                                         @Valid @RequestBody DormBuildingDTO dto) {
        return Result.ok(buildingService.update(id, dto));
    }

    @Operation(summary = "启用/停用楼栋")
    @PutMapping("/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestParam Integer status) {
        buildingService.setStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "删除楼栋（逻辑删除）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        buildingService.delete(id);
        return Result.ok();
    }
}
