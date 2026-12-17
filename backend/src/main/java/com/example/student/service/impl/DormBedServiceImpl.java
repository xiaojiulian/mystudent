package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.constant.DormConstants;
import com.example.student.dto.DormBedCreateDTO;
import com.example.student.dto.DormBedUpdateDTO;
import com.example.student.entity.DormBed;
import com.example.student.entity.DormRoom;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBedMapper;
import com.example.student.mapper.DormRoomMapper;
import com.example.student.service.DormBedService;
import com.example.student.service.support.DormViewAssembler;
import com.example.student.vo.DormBedVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DormBedServiceImpl implements DormBedService {

    private final DormBedMapper bedMapper;
    private final DormRoomMapper roomMapper;
    private final DormAssignmentMapper assignmentMapper;

    public DormBedServiceImpl(DormBedMapper bedMapper,
                              DormRoomMapper roomMapper,
                              DormAssignmentMapper assignmentMapper) {
        this.bedMapper = bedMapper;
        this.roomMapper = roomMapper;
        this.assignmentMapper = assignmentMapper;
    }

    @Override
    public List<DormBedVO> list(Long roomId, boolean onlyFree) {
        requireRoom(roomId);
        return bedMapper.listByRoom(roomId, onlyFree).stream()
                .map(DormViewAssembler::toBedVO)
                .toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormBedVO create(DormBedCreateDTO dto) {
        // design §7.6：新增床位按 room → bed 顺序加锁；持锁后计数，避免并发新增突破房间容量（AC-18）。
        DormRoom room = roomMapper.lockById(dto.roomId());
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        ensureBedNoUnique(dto.roomId(), dto.bedNo(), null);
        if (bedMapper.countByRoom(dto.roomId()) >= room.getCapacity()) {
            throw new BusinessException(409, "床位数量已达房间容量");
        }
        DormBed bed = new DormBed();
        bed.setRoomId(dto.roomId());
        bed.setBedNo(dto.bedNo().trim());
        bed.setStatus(DormConstants.BED_FREE);
        bedMapper.insert(bed);
        return toVO(bed);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormBedVO update(Long id, DormBedUpdateDTO dto) {
        DormBed bed = requireBed(id);
        if (bed.getStatus() == DormConstants.BED_OCCUPIED) {
            throw new BusinessException(409, "床位已占用，不可修改床号");
        }
        ensureBedNoUnique(bed.getRoomId(), dto.bedNo(), id);
        bed.setBedNo(dto.bedNo().trim());
        bedMapper.updateById(bed);
        return toVO(bed);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setStatus(Long id, Integer status) {
        if (status == null || status == DormConstants.BED_OCCUPIED) {
            throw new BusinessException(400, "床位占用状态由分配流程维护");
        }
        if (status != DormConstants.BED_FREE && status != DormConstants.BED_MAINTENANCE) {
            throw new BusinessException(400, "床位状态取值不合法");
        }
        DormBed bed = bedMapper.lockById(id);
        if (bed == null) {
            throw new BusinessException(404, "床位不存在");
        }
        if (assignmentMapper.countActiveByBed(id) > 0) {
            throw new BusinessException(409, "该床位仍有在住学生，无法停用或删除");
        }
        bedMapper.updateStatus(id, status);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        DormBed bed = bedMapper.lockById(id);
        if (bed == null) {
            throw new BusinessException(404, "床位不存在");
        }
        if (assignmentMapper.countActiveByBed(id) > 0) {
            throw new BusinessException(409, "该床位仍有在住学生，无法停用或删除");
        }
        bedMapper.deleteById(id);
    }

    private DormBedVO toVO(DormBed bed) {
        return new DormBedVO(
                bed.getId(),
                bed.getRoomId(),
                bed.getBedNo(),
                bed.getStatus(),
                com.example.student.util.DictUtil.dormBedStatus(bed.getStatus()),
                null, null, null, null, null, null
        );
    }

    private DormRoom requireRoom(Long roomId) {
        DormRoom room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        return room;
    }

    private DormBed requireBed(Long id) {
        DormBed bed = bedMapper.selectById(id);
        if (bed == null) {
            throw new BusinessException(404, "床位不存在");
        }
        return bed;
    }

    private void ensureBedNoUnique(Long roomId, String bedNo, Long excludeId) {
        long count = bedMapper.selectCount(Wrappers.<DormBed>lambdaQuery()
                .eq(DormBed::getRoomId, roomId)
                .eq(DormBed::getBedNo, bedNo.trim())
                .ne(excludeId != null, DormBed::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(409, "该房间内床位号已存在");
        }
    }
}
