package com.example.student.controller;

import com.example.student.dto.DormRoomDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.DormBedService;
import com.example.student.service.DormRoomService;
import com.example.student.vo.DormBedVO;
import com.example.student.vo.DormRoomDetailVO;
import com.example.student.vo.DormRoomVO;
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

@Tag(name = "宿舍管理-房间", description = "仅 ADMIN 可访问")
@RestController
@RequestMapping("/api/dorm/rooms")
@RequireRole(UserContext.ADMIN)
public class DormRoomController {

    private final DormRoomService roomService;
    private final DormBedService bedService;

    public DormRoomController(DormRoomService roomService, DormBedService bedService) {
        this.roomService = roomService;
        this.bedService = bedService;
    }

    @Operation(summary = "房间分页列表（含床位数/已住数）")
    @GetMapping
    public Result<PageResult<DormRoomVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) Integer floor,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(roomService.pageQuery(page, size, buildingId, floor, status, keyword));
    }

    @Operation(summary = "房间下拉（仅启用；onlyAvailable 仅保留有空闲床位的房间）")
    @GetMapping("/options")
    public Result<List<OptionVO>> options(@RequestParam Long buildingId,
                                          @RequestParam(defaultValue = "false") boolean onlyAvailable) {
        return Result.ok(roomService.options(buildingId, onlyAvailable));
    }

    @Operation(summary = "房间详情（含床位网格）")
    @GetMapping("/{id}")
    public Result<DormRoomDetailVO> detail(@PathVariable Long id) {
        return Result.ok(roomService.detail(id));
    }

    @Operation(summary = "房间床位列表（仅空闲可过滤）")
    @GetMapping("/{roomId}/beds")
    public Result<List<DormBedVO>> beds(@PathVariable Long roomId,
                                        @RequestParam(defaultValue = "false") boolean onlyFree) {
        return Result.ok(bedService.list(roomId, onlyFree));
    }

    @Operation(summary = "新增房间（性别继承楼栋）")
    @PostMapping
    public Result<DormRoomVO> create(@Valid @RequestBody DormRoomDTO dto) {
        return Result.ok(roomService.create(dto));
    }

    @Operation(summary = "修改房间（楼栋不可变更，容量不得小于已住数）")
    @PutMapping("/{id}")
    public Result<DormRoomVO> update(@PathVariable Long id, @Valid @RequestBody DormRoomDTO dto) {
        return Result.ok(roomService.update(id, dto));
    }

    @Operation(summary = "启用/停用/维修房间")
    @PutMapping("/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestParam Integer status) {
        roomService.setStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "删除房间（逻辑删除）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        roomService.delete(id);
        return Result.ok();
    }
}
