package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.constant.DormConstants;
import com.example.student.dto.DormTransferCreateDTO;
import com.example.student.dto.DormTransferDecisionDTO;
import com.example.student.entity.DormAssignment;
import com.example.student.entity.DormBed;
import com.example.student.entity.DormBuilding;
import com.example.student.entity.DormRoom;
import com.example.student.entity.DormTransferRequest;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBedMapper;
import com.example.student.mapper.DormBuildingMapper;
import com.example.student.mapper.DormRoomMapper;
import com.example.student.mapper.DormTransferRequestMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.UserContext;
import com.example.student.service.DormTransferService;
import com.example.student.service.support.DormViewAssembler;
import com.example.student.util.DictUtil;
import com.example.student.vo.DormTransferVO;
import com.example.student.vo.PageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@Service
public class DormTransferServiceImpl implements DormTransferService {

    private static final Logger log = LoggerFactory.getLogger(DormTransferServiceImpl.class);

    private final DormTransferRequestMapper transferMapper;
    private final DormAssignmentMapper assignmentMapper;
    private final DormBedMapper bedMapper;
    private final DormRoomMapper roomMapper;
    private final DormBuildingMapper buildingMapper;
    private final StudentMapper studentMapper;

    public DormTransferServiceImpl(DormTransferRequestMapper transferMapper,
                                   DormAssignmentMapper assignmentMapper,
                                   DormBedMapper bedMapper,
                                   DormRoomMapper roomMapper,
                                   DormBuildingMapper buildingMapper,
                                   StudentMapper studentMapper) {
        this.transferMapper = transferMapper;
        this.assignmentMapper = assignmentMapper;
        this.bedMapper = bedMapper;
        this.roomMapper = roomMapper;
        this.buildingMapper = buildingMapper;
        this.studentMapper = studentMapper;
    }

    @Override
    public PageResult<DormTransferVO> pageQuery(long page, long size, Integer status,
                                               String studentKeyword, Long studentId) {
        IPage<Map<String, Object>> result = transferMapper.pageTransfers(new Page<>(page, size),
                status, StringUtils.hasText(studentKeyword) ? studentKeyword.trim() : null, studentId);
        return new PageResult<>(result.getRecords().stream()
                .map(DormViewAssembler::toTransferVO).toList(),
                result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormTransferVO create(DormTransferCreateDTO dto) {
        Student student = studentMapper.selectById(dto.studentId());
        if (student == null) {
            throw new BusinessException(404, "学生不存在");
        }
        if (!Integer.valueOf(DormConstants.STUDENT_ENROLLED).equals(student.getStatus())) {
            throw new BusinessException(409, "学生当前非在读状态，无法调宿");
        }
        DormAssignment current = assignmentMapper.selectActiveByStudentId(dto.studentId());
        if (current == null) {
            throw new BusinessException(409, "该学生当前无在住床位");
        }
        if (dto.toBedId().equals(current.getBedId())) {
            throw new BusinessException(409, "目标床位与当前床位相同");
        }
        DormBed targetRef = bedMapper.selectById(dto.toBedId());
        if (targetRef == null) {
            throw new BusinessException(404, "床位不存在");
        }
        DormRoom targetRoomRef = roomMapper.selectById(targetRef.getRoomId());
        if (targetRoomRef == null) {
            throw new BusinessException(404, "房间不存在");
        }
        DormBuilding targetBuilding = buildingMapper.lockById(targetRoomRef.getBuildingId());
        if (targetBuilding == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        DormRoom targetRoom = roomMapper.lockById(targetRef.getRoomId());
        if (targetRoom == null) {
            throw new BusinessException(404, "房间不存在");
        }
        DormBed targetBed = bedMapper.lockById(dto.toBedId());
        if (targetBed == null) {
            throw new BusinessException(404, "床位不存在");
        }
        validateTarget(student, targetBed, targetRoom, targetBuilding);

        if (transferMapper.countPendingByStudent(dto.studentId()) > 0) {
            throw new BusinessException(409, "该学生已有待审批的调宿申请");
        }

        Long operatorId = UserContext.getUserId();
        String operatorName = operatorName();
        DormTransferRequest request = new DormTransferRequest();
        request.setStudentId(dto.studentId());
        request.setFromBedId(current.getBedId());
        request.setToBedId(dto.toBedId());
        request.setReason(dto.reason().trim());
        request.setStatus(DormConstants.TRANSFER_PENDING);
        request.setApplicantId(operatorId == null ? 0L : operatorId);
        request.setApplicantName(operatorName == null ? "" : operatorName);
        transferMapper.insert(request);

        DormBed sourceBed = bedMapper.selectById(current.getBedId());
        DormRoom sourceRoom = sourceBed == null ? null : roomMapper.selectById(sourceBed.getRoomId());
        DormBuilding sourceBuilding = sourceRoom == null ? null : buildingMapper.selectById(sourceRoom.getBuildingId());
        return new DormTransferVO(
                request.getId(),
                student.getId(),
                student.getStudentNo(),
                student.getName(),
                null,
                current.getBedId(),
                sourceBed == null ? null
                        : DormViewAssembler.bedLabel(sourceBuilding == null ? null : sourceBuilding.getBuildingNo(),
                        sourceRoom == null ? null : sourceRoom.getRoomNo(), sourceBed.getBedNo()),
                targetBed.getId(),
                DormViewAssembler.bedLabel(targetBuilding.getBuildingNo(), targetRoom.getRoomNo(), targetBed.getBedNo()),
                request.getReason(),
                DormConstants.TRANSFER_PENDING,
                DictUtil.dormTransferStatus(DormConstants.TRANSFER_PENDING),
                request.getApplicantId(),
                request.getApplicantName(),
                request.getCreatedAt(),
                null, null, null, null
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void approve(Long id, DormTransferDecisionDTO dto) {
        DormTransferRequest request = transferMapper.lockById(id);
        if (request == null) {
            throw new BusinessException(404, "调宿申请不存在");
        }
        if (!Integer.valueOf(DormConstants.TRANSFER_PENDING).equals(request.getStatus())) {
            throw new BusinessException(409, "该申请已处理");
        }
        Student student = studentMapper.selectById(request.getStudentId());
        if (student == null) {
            throw new BusinessException(404, "学生不存在");
        }
        DormAssignment current = assignmentMapper.lockActiveByStudentId(request.getStudentId());
        if (current == null || !request.getFromBedId().equals(current.getBedId())) {
            throw new BusinessException(409, "学生当前住宿记录已变化，请重新发起申请");
        }

        DormBed sourceBedRef = bedMapper.selectById(current.getBedId());
        DormBed targetBedRef = bedMapper.selectById(request.getToBedId());
        if (sourceBedRef == null || targetBedRef == null) {
            throw new BusinessException(404, "床位不存在");
        }
        DormRoom sourceRoomRef = roomMapper.selectById(sourceBedRef.getRoomId());
        DormRoom targetRoomRef = roomMapper.selectById(targetBedRef.getRoomId());
        if (sourceRoomRef == null || targetRoomRef == null) {
            throw new BusinessException(404, "房间不存在");
        }
        lockGraph(sourceBedRef, sourceRoomRef, targetBedRef, targetRoomRef);

        DormBed sourceBed = bedMapper.lockById(sourceBedRef.getId());
        DormBed targetBed = bedMapper.lockById(targetBedRef.getId());
        DormRoom targetRoom = roomMapper.lockById(targetRoomRef.getId());
        DormBuilding targetBuilding = buildingMapper.lockById(targetRoomRef.getBuildingId());
        if (sourceBed == null || targetBed == null || targetRoom == null || targetBuilding == null) {
            throw new BusinessException(404, "目标床位或房间不存在");
        }
        if (targetBed.getId().equals(sourceBed.getId())) {
            throw new BusinessException(409, "目标床位与当前床位相同");
        }
        validateTarget(student, targetBed, targetRoom, targetBuilding);

        Long operatorId = UserContext.getUserId();
        String operatorName = operatorName();
        LocalDateTime now = LocalDateTime.now();

        current.setStatus(DormConstants.ASSIGNMENT_TRANSFERRED_OUT);
        current.setCheckOutAt(now);
        assignmentMapper.updateById(current);
        bedMapper.updateStatus(sourceBed.getId(), DormConstants.BED_FREE);
        int updated = bedMapper.updateStatusIf(targetBed.getId(),
                DormConstants.BED_OCCUPIED, DormConstants.BED_FREE);
        if (updated == 0) {
            throw new BusinessException(409, "目标床位已被占用或不可用，请重新选择");
        }

        DormAssignment assignment = new DormAssignment();
        assignment.setStudentId(student.getId());
        assignment.setBedId(targetBed.getId());
        assignment.setRoomId(targetRoom.getId());
        assignment.setBuildingId(targetBuilding.getId());
        assignment.setCheckInAt(now);
        assignment.setStatus(DormConstants.ASSIGNMENT_ACTIVE);
        assignment.setOperatorId(operatorId == null ? 0L : operatorId);
        assignment.setOperatorName(operatorName == null ? "" : operatorName);
        assignmentMapper.insert(assignment);

        request.setStatus(DormConstants.TRANSFER_APPROVED);
        request.setApproverId(operatorId);
        request.setApproverName(operatorName);
        request.setApproveRemark(dto == null ? null : dto.remark());
        request.setApprovedAt(now);
        transferMapper.updateById(request);

        log.info("dorm transfer approve: operator={}, request={}, from={}, to={}",
                operatorId, id, sourceBed.getId(), targetBed.getId());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reject(Long id, DormTransferDecisionDTO dto) {
        DormTransferRequest request = transferMapper.lockById(id);
        if (request == null) {
            throw new BusinessException(404, "调宿申请不存在");
        }
        if (!Integer.valueOf(DormConstants.TRANSFER_PENDING).equals(request.getStatus())) {
            throw new BusinessException(409, "该申请已处理");
        }
        if (dto == null || !StringUtils.hasText(dto.remark())) {
            throw new BusinessException(400, "请填写驳回意见");
        }
        request.setStatus(DormConstants.TRANSFER_REJECTED);
        request.setApproverId(UserContext.getUserId());
        request.setApproverName(operatorName());
        request.setApproveRemark(dto.remark().trim());
        request.setApprovedAt(LocalDateTime.now());
        transferMapper.updateById(request);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(Long id) {
        DormTransferRequest request = transferMapper.lockById(id);
        if (request == null) {
            throw new BusinessException(404, "调宿申请不存在");
        }
        if (!Integer.valueOf(DormConstants.TRANSFER_PENDING).equals(request.getStatus())) {
            throw new BusinessException(409, "该申请已处理");
        }
        request.setStatus(DormConstants.TRANSFER_CANCELLED);
        request.setApproverId(UserContext.getUserId());
        request.setApproverName(operatorName());
        request.setApprovedAt(LocalDateTime.now());
        transferMapper.updateById(request);
    }

    private void validateTarget(Student student, DormBed targetBed, DormRoom targetRoom,
                                DormBuilding targetBuilding) {
        if (!Integer.valueOf(DormConstants.BED_FREE).equals(targetBed.getStatus())) {
            if (Integer.valueOf(DormConstants.BED_OCCUPIED).equals(targetBed.getStatus())) {
                throw new BusinessException(409, "目标床位已被占用或不可用，请重新选择");
            }
            throw new BusinessException(409, "目标床位已被占用或不可用，请重新选择");
        }
        if (!Integer.valueOf(DormConstants.ROOM_ENABLED).equals(targetRoom.getStatus())
                || !Integer.valueOf(DormConstants.BUILDING_ENABLED).equals(targetBuilding.getStatus())) {
            throw new BusinessException(409, "该房间已停用或维修中");
        }
        if (!student.getGender().equals(targetRoom.getGender())) {
            throw new BusinessException(409, "学生性别与房间性别不一致");
        }
        if (bedMapper.countOccupiedByRoom(targetRoom.getId()) >= targetRoom.getCapacity()) {
            throw new BusinessException(409, "该房间床位已满");
        }
    }

    /** 按 building(id) → room(id) → bed(id) 升序加锁，避免交叉等待（design §7.6）。 */
    private void lockGraph(DormBed sourceBed, DormRoom sourceRoom,
                           DormBed targetBed, DormRoom targetRoom) {
        Set<Long> buildingIds = new TreeSet<>();
        buildingIds.add(sourceRoom.getBuildingId());
        buildingIds.add(targetRoom.getBuildingId());
        buildingIds.forEach(buildingMapper::lockById);

        Set<Long> roomIds = new TreeSet<>();
        roomIds.add(sourceRoom.getId());
        roomIds.add(targetRoom.getId());
        roomIds.forEach(roomMapper::lockById);

        Set<Long> bedIds = new TreeSet<>();
        bedIds.add(sourceBed.getId());
        bedIds.add(targetBed.getId());
        bedIds.forEach(bedMapper::lockById);
    }

    private String operatorName() {
        return UserContext.get() == null ? null : UserContext.get().realName();
    }
}
