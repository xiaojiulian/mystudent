package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.constant.DormConstants;
import com.example.student.dto.DormRoomDTO;
import com.example.student.entity.DormBed;
import com.example.student.entity.DormBuilding;
import com.example.student.entity.DormRoom;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBedMapper;
import com.example.student.mapper.DormBuildingMapper;
import com.example.student.mapper.DormRoomMapper;
import com.example.student.service.DormBedService;
import com.example.student.service.DormRoomService;
import com.example.student.service.support.DormViewAssembler;
import com.example.student.vo.DormRoomDetailVO;
import com.example.student.vo.DormRoomVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Service
public class DormRoomServiceImpl implements DormRoomService {

    private final DormRoomMapper roomMapper;
    private final DormBuildingMapper buildingMapper;
    private final DormBedMapper bedMapper;
    private final DormBedService bedService;
    private final DormAssignmentMapper assignmentMapper;

    public DormRoomServiceImpl(DormRoomMapper roomMapper,
                               DormBuildingMapper buildingMapper,
                               DormBedMapper bedMapper,
                               DormBedService bedService,
                               DormAssignmentMapper assignmentMapper) {
        this.roomMapper = roomMapper;
        this.buildingMapper = buildingMapper;
        this.bedMapper = bedMapper;
        this.bedService = bedService;
        this.assignmentMapper = assignmentMapper;
    }

    @Override
    public PageResult<DormRoomVO> pageQuery(long page, long size, Long buildingId, Integer floor,
                                            Integer status, String keyword) {
        IPage<Map<String, Object>> result = roomMapper.pageRooms(new Page<>(page, size),
                buildingId, floor, status, StringUtils.hasText(keyword) ? keyword.trim() : null);
        return new PageResult<>(result.getRecords().stream()
                .map(DormViewAssembler::toRoomVO).toList(),
                result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public List<OptionVO> options(Long buildingId, boolean onlyAvailable) {
        if (buildingId == null) {
            return List.of();
        }
        return roomMapper.options(buildingId, onlyAvailable).stream()
                .map(row -> OptionVO.of(DormViewAssembler.asLong(row.get("id")),
                        DormViewAssembler.asString(row.get("label")),
                        "空闲" + DormViewAssembler.asInteger(row.get("free_count"))
                                + "/已建" + DormViewAssembler.asInteger(row.get("bed_count"))
                                + "/容量" + DormViewAssembler.asInteger(row.get("capacity"))))
                .toList();
    }

    @Override
    public DormRoomDetailVO detail(Long id) {
        DormRoom room = requireRoom(id);
        DormBuilding building = buildingMapper.selectById(room.getBuildingId());
        int bedCount = (int) bedMapper.countByRoom(id);
        int occupied = (int) bedMapper.countOccupiedByRoom(id);
        return new DormRoomDetailVO(
                DormViewAssembler.toRoomVO(room, building, bedCount, occupied),
                bedService.list(id, false)
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormRoomVO create(DormRoomDTO dto) {
        // design §7.6：新房间按 building 加锁，与楼栋编辑（性别/层数）串行，避免并发下写入不一致。
        DormBuilding building = buildingMapper.lockById(dto.buildingId());
        if (building == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        ensureRoomNoUnique(dto.buildingId(), dto.roomNo(), null);
        if (dto.floor() > building.getFloors()) {
            throw new BusinessException(409, "楼层超出楼栋层数");
        }
        DormRoom room = new DormRoom();
        room.setBuildingId(dto.buildingId());
        room.setRoomNo(dto.roomNo().trim());
        room.setFloor(dto.floor());
        room.setCapacity(dto.capacity());
        room.setGender(building.getGender());
        room.setStatus(DormConstants.ROOM_ENABLED);
        room.setRemark(dto.remark());
        roomMapper.insert(room);
        return DormViewAssembler.toRoomVO(room, building, 0, 0);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormRoomVO update(Long id, DormRoomDTO dto) {
        // design §7.6：房间编辑按 building → room 加锁，持锁后再校验容量与已住人数，避免与分配并发。
        DormRoom ref = requireRoom(id);
        DormBuilding building = buildingMapper.lockById(ref.getBuildingId());
        if (building == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        DormRoom room = roomMapper.lockById(id);
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        if (!room.getBuildingId().equals(dto.buildingId())) {
            throw new BusinessException(409, "房间所属楼栋不可变更");
        }
        ensureRoomNoUnique(room.getBuildingId(), dto.roomNo(), id);
        if (dto.floor() > building.getFloors()) {
            throw new BusinessException(409, "楼层超出楼栋层数");
        }
        long occupied = bedMapper.countOccupiedByRoom(id);
        if (dto.capacity() < occupied) {
            throw new BusinessException(409, "容量不能小于当前已住人数");
        }
        room.setRoomNo(dto.roomNo().trim());
        room.setFloor(dto.floor());
        room.setCapacity(dto.capacity());
        room.setRemark(dto.remark());
        roomMapper.updateById(room);
        int bedCount = (int) bedMapper.countByRoom(id);
        return DormViewAssembler.toRoomVO(room, building, bedCount, (int) occupied);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setStatus(Long id, Integer status) {
        if (status == null || (status != DormConstants.ROOM_ENABLED
                && status != DormConstants.ROOM_DISABLED
                && status != DormConstants.ROOM_MAINTENANCE)) {
            throw new BusinessException(400, "房间状态取值不合法");
        }
        DormRoom room = roomMapper.lockById(id);
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        if (status != DormConstants.ROOM_ENABLED && assignmentMapper.countActiveByRoom(id) > 0) {
            throw new BusinessException(409, "该房间仍有在住学生，无法停用或删除");
        }
        room.setStatus(status);
        roomMapper.updateById(room);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        DormRoom room = roomMapper.lockById(id);
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        long bedCount = bedMapper.selectCount(Wrappers.<DormBed>lambdaQuery()
                .eq(DormBed::getRoomId, id));
        if (bedCount > 0) {
            throw new BusinessException(409, "该房间下仍有床位，无法删除");
        }
        roomMapper.deleteById(id);
    }

    private DormRoom requireRoom(Long id) {
        DormRoom room = roomMapper.selectById(id);
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        return room;
    }

    private void ensureRoomNoUnique(Long buildingId, String roomNo, Long excludeId) {
        long count = roomMapper.selectCount(Wrappers.<DormRoom>lambdaQuery()
                .eq(DormRoom::getBuildingId, buildingId)
                .eq(DormRoom::getRoomNo, roomNo.trim())
                .ne(excludeId != null, DormRoom::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(409, "该楼栋下房号已存在");
        }
    }
}
