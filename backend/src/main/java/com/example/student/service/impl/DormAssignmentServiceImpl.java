package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.constant.DormConstants;
import com.example.student.dto.DormAssignmentDTO;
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
import com.example.student.mapper.DormStudentMapper;
import com.example.student.mapper.DormTransferRequestMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.UserContext;
import com.example.student.service.DormAssignmentService;
import com.example.student.service.support.DormViewAssembler;
import com.example.student.util.DictUtil;
import com.example.student.vo.DormAssignmentVO;
import com.example.student.vo.DormInResidenceOptionVO;
import com.example.student.vo.DormStudentAssignVO;
import com.example.student.vo.DormStudentHistoryVO;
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

@Service
public class DormAssignmentServiceImpl implements DormAssignmentService {

    private static final Logger log = LoggerFactory.getLogger(DormAssignmentServiceImpl.class);

    private final DormAssignmentMapper assignmentMapper;
    private final DormTransferRequestMapper transferMapper;
    private final DormBedMapper bedMapper;
    private final DormRoomMapper roomMapper;
    private final DormBuildingMapper buildingMapper;
    private final DormStudentMapper dormStudentMapper;
    private final StudentMapper studentMapper;

    public DormAssignmentServiceImpl(DormAssignmentMapper assignmentMapper,
                                     DormTransferRequestMapper transferMapper,
                                     DormBedMapper bedMapper,
                                     DormRoomMapper roomMapper,
                                     DormBuildingMapper buildingMapper,
                                     DormStudentMapper dormStudentMapper,
                                     StudentMapper studentMapper) {
        this.assignmentMapper = assignmentMapper;
        this.transferMapper = transferMapper;
        this.bedMapper = bedMapper;
        this.roomMapper = roomMapper;
        this.buildingMapper = buildingMapper;
        this.dormStudentMapper = dormStudentMapper;
        this.studentMapper = studentMapper;
    }

    @Override
    public PageResult<DormStudentAssignVO> pageAvailableStudents(long page, long size, String keyword,
                                                                 Long clazzId, boolean onlyUnassigned) {
        IPage<Map<String, Object>> result = dormStudentMapper.pageAvailableStudents(
                new Page<>(page, size), StringUtils.hasText(keyword) ? keyword.trim() : null,
                clazzId, onlyUnassigned);
        return new PageResult<>(result.getRecords().stream()
                .map(DormViewAssembler::toStudentAssignVO).toList(),
                result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public List<DormInResidenceOptionVO> inResidenceStudents(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return List.of();
        }
        return dormStudentMapper.listInResidenceStudents(keyword.trim()).stream()
                .map(DormViewAssembler::toInResidenceVO)
                .toList();
    }

    @Override
    public PageResult<DormAssignmentVO> pageAssignments(long page, long size, String studentKeyword,
                                                        Long buildingId, Long roomId, Integer status) {
        boolean live = status != null && status == DormConstants.ASSIGNMENT_ACTIVE;
        IPage<Map<String, Object>> result = assignmentMapper.pageAssignments(
                new Page<>(page, size),
                StringUtils.hasText(studentKeyword) ? studentKeyword.trim() : null,
                buildingId, roomId, status, live);
        return new PageResult<>(result.getRecords().stream()
                .map(DormViewAssembler::toAssignmentVO).toList(),
                result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DormAssignmentVO assign(DormAssignmentDTO dto) {
        Long locked = studentMapper.lockById(dto.studentId());
        if (locked == null) {
            throw new BusinessException(404, "学生不存在");
        }
        Student student = studentMapper.selectById(dto.studentId());
        if (student == null) {
            throw new BusinessException(404, "学生不存在");
        }
        if (!Integer.valueOf(DormConstants.STUDENT_ENROLLED).equals(student.getStatus())) {
            throw new BusinessException(409, "仅在读学生可分配宿舍");
        }

        DormBed bedRef = bedMapper.selectById(dto.bedId());
        if (bedRef == null) {
            throw new BusinessException(404, "床位不存在");
        }
        DormRoom roomRef = roomMapper.selectById(bedRef.getRoomId());
        if (roomRef == null) {
            throw new BusinessException(404, "房间不存在");
        }
        DormBuilding building = buildingMapper.lockById(roomRef.getBuildingId());
        if (building == null) {
            throw new BusinessException(404, "楼栋不存在");
        }
        DormRoom room = roomMapper.lockById(bedRef.getRoomId());
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        DormBed bed = bedMapper.lockById(dto.bedId());
        if (bed == null) {
            throw new BusinessException(404, "床位不存在");
        }

        if (!Integer.valueOf(DormConstants.BED_FREE).equals(bed.getStatus())) {
            if (Integer.valueOf(DormConstants.BED_OCCUPIED).equals(bed.getStatus())) {
                throw new BusinessException(409, "该床位已占用");
            }
            throw new BusinessException(409, "该床位维修停用中");
        }
        if (!Integer.valueOf(DormConstants.ROOM_ENABLED).equals(room.getStatus())) {
            throw new BusinessException(409, "该房间已停用或维修中");
        }
        if (!Integer.valueOf(DormConstants.BUILDING_ENABLED).equals(building.getStatus())) {
            throw new BusinessException(409, "该楼栋已停用");
        }
        if (!student.getGender().equals(room.getGender())) {
            throw new BusinessException(409, "学生性别与房间性别不一致");
        }
        if (bedMapper.countOccupiedByRoom(room.getId()) >= room.getCapacity()) {
            throw new BusinessException(409, "该房间床位已满");
        }
        if (assignmentMapper.countActiveByStudent(dto.studentId()) > 0) {
            throw new BusinessException(409, "该学生已有在住床位");
        }

        Long operatorId = UserContext.getUserId();
        String operatorName = operatorName();
        LocalDateTime now = LocalDateTime.now();
        DormAssignment assignment = new DormAssignment();
        assignment.setStudentId(student.getId());
        assignment.setBedId(bed.getId());
        assignment.setRoomId(room.getId());
        assignment.setBuildingId(building.getId());
        assignment.setCheckInAt(now);
        assignment.setStatus(DormConstants.ASSIGNMENT_ACTIVE);
        assignment.setOperatorId(operatorId == null ? 0L : operatorId);
        assignment.setOperatorName(operatorName == null ? "" : operatorName);
        assignmentMapper.insert(assignment);

        int updated = bedMapper.updateStatusIf(bed.getId(),
                DormConstants.BED_OCCUPIED, DormConstants.BED_FREE);
        if (updated == 0) {
            throw new BusinessException(409, "该床位已占用");
        }

        log.info("dorm assign: operator={}, student={}, bed={}", operatorId, student.getId(), bed.getId());

        Map<String, Object> studentRow = dormStudentMapper.selectStudentForHistory(student.getId());
        String clazzName = studentRow == null ? null : DormViewAssembler.asString(studentRow.get("clazz_name"));
        return new DormAssignmentVO(
                assignment.getId(),
                student.getId(),
                student.getStudentNo(),
                student.getName(),
                student.getGender(),
                DictUtil.gender(student.getGender()),
                student.getClazzId(),
                clazzName,
                building.getId(),
                building.getBuildingNo(),
                building.getName(),
                room.getId(),
                room.getRoomNo(),
                bed.getId(),
                bed.getBedNo(),
                DormViewAssembler.bedLabel(building.getBuildingNo(), room.getRoomNo(), bed.getBedNo()),
                now,
                null,
                DormConstants.ASSIGNMENT_ACTIVE,
                DictUtil.dormAssignmentStatus(DormConstants.ASSIGNMENT_ACTIVE),
                assignment.getOperatorName(),
                false,
                assignment.getCreatedAt()
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void checkout(Long assignmentId) {
        DormAssignment snapshot = assignmentMapper.selectById(assignmentId);
        if (snapshot == null) {
            throw new BusinessException(404, "住宿记录不存在");
        }
        List<DormTransferRequest> pending = transferMapper.lockPendingByStudent(snapshot.getStudentId());

        DormAssignment assignment = assignmentMapper.lockById(assignmentId);
        if (assignment == null) {
            throw new BusinessException(404, "住宿记录不存在");
        }
        if (!Integer.valueOf(DormConstants.ASSIGNMENT_ACTIVE).equals(assignment.getStatus())) {
            throw new BusinessException(409, "该住宿记录不在住，无法退宿");
        }
        DormRoom room = roomMapper.lockById(assignment.getRoomId());
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        DormBed bed = bedMapper.lockById(assignment.getBedId());
        if (bed == null) {
            throw new BusinessException(404, "床位不存在");
        }

        Long operatorId = UserContext.getUserId();
        String operatorName = operatorName();
        LocalDateTime now = LocalDateTime.now();
        assignment.setStatus(DormConstants.ASSIGNMENT_CHECKED_OUT);
        assignment.setCheckOutAt(now);
        assignmentMapper.updateById(assignment);
        bedMapper.updateStatus(assignment.getBedId(), DormConstants.BED_FREE);

        // D-20 / R-17：同事务自动撤销在途待审批申请，避免悬挂单阻塞再次发起。
        for (DormTransferRequest request : pending) {
            request.setStatus(DormConstants.TRANSFER_CANCELLED);
            request.setApproverId(operatorId);
            request.setApproverName(operatorName);
            request.setApprovedAt(now);
            transferMapper.updateById(request);
        }

        log.info("dorm checkout: operator={}, assignment={}, bed={}",
                operatorId, assignmentId, assignment.getBedId());
    }

    @Override
    public DormStudentHistoryVO studentHistory(Long studentId) {
        if (dormStudentMapper.countStudentAnyDeleted(studentId) == 0) {
            throw new BusinessException(404, "学生不存在");
        }
        Map<String, Object> student = dormStudentMapper.selectStudentForHistory(studentId);
        List<DormAssignmentVO> assignments = assignmentMapper.listByStudentHistory(studentId).stream()
                .map(DormViewAssembler::toAssignmentVO)
                .toList();
        List<com.example.student.vo.DormTransferVO> transfers = transferMapper.listByStudent(studentId).stream()
                .map(DormViewAssembler::toTransferVO)
                .toList();
        Integer gender = DormViewAssembler.asInteger(student.get("gender"));
        Integer status = DormViewAssembler.asInteger(student.get("student_status"));
        Integer deleted = DormViewAssembler.asInteger(student.get("student_deleted"));
        return new DormStudentHistoryVO(
                studentId,
                DormViewAssembler.asString(student.get("student_no")),
                DormViewAssembler.asString(student.get("student_name")),
                gender,
                DictUtil.gender(gender),
                DormViewAssembler.asString(student.get("clazz_name")),
                status,
                DictUtil.studentStatus(status),
                deleted != null && deleted != 0,
                assignments,
                transfers
        );
    }

    private String operatorName() {
        return UserContext.get() == null ? null : UserContext.get().realName();
    }
}
