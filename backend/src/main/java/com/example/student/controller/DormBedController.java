package com.example.student.controller;

import com.example.student.dto.DormBedCreateDTO;
import com.example.student.dto.DormBedUpdateDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.DormBedService;
import com.example.student.vo.DormBedVO;
import com.example.student.vo.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "宿舍管理-床位", description = "仅 ADMIN 可访问")
@RestController
@RequestMapping("/api/dorm/beds")
@RequireRole(UserContext.ADMIN)
public class DormBedController {

    private final DormBedService bedService;

    public DormBedController(DormBedService bedService) {
        this.bedService = bedService;
    }

    @Operation(summary = "新增床位（同房间床号唯一，不超过容量）")
    @PostMapping
    public Result<DormBedVO> create(@Valid @RequestBody DormBedCreateDTO dto) {
        return Result.ok(bedService.create(dto));
    }

    @Operation(summary = "修改床位号（已占用床位不可改号）")
    @PutMapping("/{id}")
    public Result<DormBedVO> update(@PathVariable Long id,
                                    @Valid @RequestBody DormBedUpdateDTO dto) {
        return Result.ok(bedService.update(id, dto));
    }

    @Operation(summary = "启用/维修床位（占用状态由分配流程维护）")
    @PutMapping("/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestParam Integer status) {
        bedService.setStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "删除床位（逻辑删除）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        bedService.delete(id);
        return Result.ok();
    }
}
