package com.example.student.service.impl;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 调宿关键校验（AC-10/AC-12/AC-13/AC-14，D-10/Q-17）。 */
class DormTransferServiceImplTest {

    private DormTransferRequestMapper transferMapper;
    private DormAssignmentMapper assignmentMapper;
    private DormBedMapper bedMapper;
    private DormRoomMapper roomMapper;
    private DormBuildingMapper buildingMapper;
    private StudentMapper studentMapper;
    private DormTransferServiceImpl service;

    @BeforeEach
    void setUp() {
        transferMapper = mock(DormTransferRequestMapper.class);
        assignmentMapper = mock(DormAssignmentMapper.class);
        bedMapper = mock(DormBedMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        studentMapper = mock(StudentMapper.class);
        service = new DormTransferServiceImpl(transferMapper, assignmentMapper, bedMapper,
                roomMapper, buildingMapper, studentMapper);
    }

    private Student student(int status) {
        Student student = new Student();
        student.setId(9L);
        student.setStudentNo("20240001");
        student.setName("王浩然");
        student.setGender(1);
        student.setStatus(status);
        return student;
    }

    private DormAssignment current(Long bedId) {
        DormAssignment assignment = new DormAssignment();
        assignment.setId(1L);
        assignment.setStudentId(9L);
        assignment.setBedId(bedId);
        assignment.setStatus(1);
        return assignment;
    }

    private DormBed bed(Long id, Long roomId, int status) {
        DormBed bed = new DormBed();
        bed.setId(id);
        bed.setRoomId(roomId);
        bed.setBedNo(String.valueOf(id));
        bed.setStatus(status);
        return bed;
    }

    private DormRoom room(Long id, Long buildingId, int capacity, int status, int gender) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setBuildingId(buildingId);
        room.setRoomNo("101");
        room.setFloor(1);
        room.setCapacity(capacity);
        room.setStatus(status);
        room.setGender(gender);
        return room;
    }

    private DormBuilding building(int status) {
        DormBuilding building = new DormBuilding();
        building.setId(200L);
        building.setBuildingNo("B01");
        building.setName("一号楼");
        building.setGender(1);
        building.setFloors(6);
        building.setStatus(status);
        return building;
    }

    @Test
    void noActiveAssignmentRejected() {
        when(studentMapper.selectById(9L)).thenReturn(student(1));
        when(assignmentMapper.selectActiveByStudentId(9L)).thenReturn(null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormTransferCreateDTO(9L, 20L, "换宿舍")));
        assertEquals(409, ex.getCode());
        assertEquals("该学生当前无在住床位", ex.getMessage());
    }

    @Test
    void sameBedRejected() {
        when(studentMapper.selectById(9L)).thenReturn(student(1));
        when(assignmentMapper.selectActiveByStudentId(9L)).thenReturn(current(20L));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormTransferCreateDTO(9L, 20L, "换宿舍")));
        assertEquals(409, ex.getCode());
        assertEquals("目标床位与当前床位相同", ex.getMessage());
    }

    @Test
    void notEnrolledStudentRejected() {
        when(studentMapper.selectById(9L)).thenReturn(student(2));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormTransferCreateDTO(9L, 20L, "换宿舍")));
        assertEquals(409, ex.getCode());
        assertEquals("学生当前非在读状态，无法调宿", ex.getMessage());
    }

    @Test
    void fullTargetRoomRejectedEvenWhenSameRoom() {
        when(studentMapper.selectById(9L)).thenReturn(student(1));
        when(assignmentMapper.selectActiveByStudentId(9L)).thenReturn(current(10L));
        when(bedMapper.selectById(20L)).thenReturn(bed(20L, 100L, 0));
        when(roomMapper.selectById(100L)).thenReturn(room(100L, 200L, 2, 1, 1));
        when(buildingMapper.lockById(200L)).thenReturn(building(1));
        when(roomMapper.lockById(100L)).thenReturn(room(100L, 200L, 2, 1, 1));
        when(bedMapper.lockById(20L)).thenReturn(bed(20L, 100L, 0));
        when(bedMapper.countOccupiedByRoom(100L)).thenReturn(2L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormTransferCreateDTO(9L, 20L, "换床")));
        assertEquals(409, ex.getCode());
        assertEquals("该房间床位已满", ex.getMessage());
    }

    @Test
    void targetBedOccupiedRejected() {
        when(studentMapper.selectById(9L)).thenReturn(student(1));
        when(assignmentMapper.selectActiveByStudentId(9L)).thenReturn(current(10L));
        when(bedMapper.selectById(20L)).thenReturn(bed(20L, 100L, 1));
        when(roomMapper.selectById(100L)).thenReturn(room(100L, 200L, 4, 1, 1));
        when(buildingMapper.lockById(200L)).thenReturn(building(1));
        when(roomMapper.lockById(100L)).thenReturn(room(100L, 200L, 4, 1, 1));
        when(bedMapper.lockById(20L)).thenReturn(bed(20L, 100L, 1));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormTransferCreateDTO(9L, 20L, "换床")));
        assertEquals(409, ex.getCode());
    }

    @Test
    void repeatApproveRejected() {
        DormTransferRequest request = new DormTransferRequest();
        request.setId(5L);
        request.setStatus(1);
        when(transferMapper.lockById(5L)).thenReturn(request);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.approve(5L, new DormTransferDecisionDTO("ok")));
        assertEquals(409, ex.getCode());
        assertEquals("该申请已处理", ex.getMessage());
    }

    @Test
    void rejectWithoutRemarkRejected() {
        DormTransferRequest request = new DormTransferRequest();
        request.setId(5L);
        request.setStatus(0);
        when(transferMapper.lockById(5L)).thenReturn(request);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.reject(5L, new DormTransferDecisionDTO("  ")));
        assertEquals(400, ex.getCode());
        assertEquals("请填写驳回意见", ex.getMessage());
    }

    @Test
    void cancelHandledRequestRejected() {
        DormTransferRequest request = new DormTransferRequest();
        request.setId(5L);
        request.setStatus(3);
        when(transferMapper.lockById(5L)).thenReturn(request);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.cancel(5L));
        assertEquals(409, ex.getCode());
        assertEquals("该申请已处理", ex.getMessage());
    }
}
