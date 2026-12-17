package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.constant.DormConstants;
import com.example.student.dto.DormBuildingDTO;
import com.example.student.entity.DormBuilding;
import com.example.student.entity.DormRoom;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBuildingMapper;
import com.example.student.mapper.DormRoomMapper;
import com.example.student.service.DormBuildingService;
import com.example.student.service.support.DormViewAssembler;
import com.example.student.util.DictUtil;
import com.example.student.vo.DormBuildingVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class DormBuildingServiceImpl implements DormBuildingService {

    private final DormBuildingMapper buildingMapper;
    private final DormRoomMapper roomMapper;
    private final DormAssignmentMapper assignmentMapper;

    public DormBuildingServiceImpl(DormBuildingMapper buildingMapper,
                                   DormRoomMapper roomMapper,
                                   DormAssignmentMapper assignmentMapper) {
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.assignmentMapper = assignmentMapper;
    }

    @Override
    public PageResult<DormBuildingVO> pageQuery(long page, long size, String keyword,
                                                Integer gender, Integer status) {
        Page<DormBuilding> result = buildingMapper.selectPage(new Page<>(page, size),
                Wrappers.<DormBuilding>lambdaQuery()
                        .and(StringUtils.hasText(keyword), wrapper -> wrapper
                                .like(DormBuilding::getBuildingNo, keyword)
                                .or()
                                .like(DormBuilding::getName, keyword))
                        .eq(gender != null, DormBuilding::getGender, gender)
                        .eq(status != null, DormBuilding::getStatus, status)
                        .orderByAsc(DormBuilding::getBuildingNo)
                        .orderByAsc(DormBuilding::getId));
        return new PageResult<>(result.getRecords().stream()
                .map(DormViewAssembler::toBuildingVO).toList(),
                result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public List<OptionVO> options(Integer gender) {
        if (gender != null) {
            DictUtil.requireRange(gender, DormConstants.GENDER_MALE, DormConstants.GENDER_FEMALE, "性别");
        }
        return buildingMapper.selectList(Wrappers.<DormBuilding>lambdaQuery()
                        .eq(DormBuilding::getStatus, DormConstants.BUILDING_ENABLED)
                        .eq(gender != null, DormBuilding::getGender, gender)
                        .orderByAsc(DormBuilding::getBuildingNo))
                .stream()
                .map(building -> OptionVO.of(building.getId(),
                        building.getBuildingNo() + " " + building.getName(),
                        DictUtil.gender(building.getGender())))
                .toList();
    }

    @Override
    public DormBuildingVO detail(Long id) {
        return DormViewAssembler.toBuildingVO(requireBuilding(id));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormBuildingVO create(DormBuildingDTO dto) {
        ensureBuildingNoUnique(dto.buildingNo().trim(), null);
        DormBuilding building = new DormBuilding();
        apply(building, dto);
        building.setStatus(DormConstants.BUILDING_ENABLED);
        buildingMapper.insert(building);
        return DormViewAssembler.toBuildingVO(building);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormBuildingVO update(Long id, DormBuildingDTO dto) {
        // design §7.6：楼栋编辑持有楼栋行锁，与房间新增/编辑串行（性别、层数一致性）。
        DormBuilding building = buildingMapper.lockById(id);
        if (building == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        ensureBuildingNoUnique(dto.buildingNo().trim(), id);
        long roomCount = countRooms(id);
        if (!dto.gender().equals(building.getGender()) && roomCount > 0) {
            throw new BusinessException(409, "该楼栋下已有房间，不能修改楼栋性别");
        }
        Integer maxFloor = roomMapper.maxFloorByBuilding(id);
        if (maxFloor != null && dto.floors() < maxFloor) {
            throw new BusinessException(409, "楼栋层数不能小于已有房间的楼层");
        }
        apply(building, dto);
        buildingMapper.updateById(building);
        return DormViewAssembler.toBuildingVO(building);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setStatus(Long id, Integer status) {
        if (status == null || (status != DormConstants.BUILDING_ENABLED
                && status != DormConstants.BUILDING_DISABLED)) {
            throw new BusinessException(400, "楼栋状态取值不合法");
        }
        DormBuilding building = buildingMapper.lockById(id);
        if (building == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        if (status == DormConstants.BUILDING_DISABLED
                && assignmentMapper.countActiveByBuilding(id) > 0) {
            throw new BusinessException(409, "该楼栋仍有在住学生，无法停用");
        }
        building.setStatus(status);
        buildingMapper.updateById(building);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        DormBuilding building = buildingMapper.lockById(id);
        if (building == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        if (countRooms(id) > 0) {
            throw new BusinessException(409, "该楼栋下仍有房间，无法删除");
        }
        buildingMapper.deleteById(id);
    }

    private DormBuilding requireBuilding(Long id) {
        DormBuilding building = buildingMapper.selectById(id);
        if (building == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        return building;
    }

    private long countRooms(Long buildingId) {
        return roomMapper.selectCount(Wrappers.<DormRoom>lambdaQuery()
                .eq(DormRoom::getBuildingId, buildingId));
    }

    private void ensureBuildingNoUnique(String buildingNo, Long excludeId) {
        long count = buildingMapper.selectCount(Wrappers.<DormBuilding>lambdaQuery()
                .eq(DormBuilding::getBuildingNo, buildingNo)
                .ne(excludeId != null, DormBuilding::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(409, "楼栋编号已存在");
        }
    }

    private void apply(DormBuilding building, DormBuildingDTO dto) {
        building.setBuildingNo(dto.buildingNo().trim());
        building.setName(dto.name().trim());
        building.setGender(dto.gender());
        building.setFloors(dto.floors());
        building.setRemark(dto.remark());
    }
}
