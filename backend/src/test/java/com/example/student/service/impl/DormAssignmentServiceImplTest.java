package com.example.student.service.impl;

import com.example.student.dto.DormAssignmentDTO;
import com.example.student.entity.DormAssignment;
import com.example.student.entity.DormBed;
import com.example.student.entity.DormBuilding;
import com.example.student.entity.DormRoom;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBedMapper;
import com.example.student.mapper.DormBuildingMapper;
import com.example.student.mapper.DormRoomMapper;
import com.example.student.mapper.DormStudentMapper;
import com.example.student.mapper.DormTransferRequestMapper;
import com.example.student.mapper.StudentMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 分配 / 退宿关键校验（AC-05/AC-07/AC-08/AC-09）。 */
class DormAssignmentServiceImplTest {

    private DormAssignmentMapper assignmentMapper;
    private DormTransferRequestMapper transferMapper;
    private DormBedMapper bedMapper;
    private DormRoomMapper roomMapper;
    private DormBuildingMapper buildingMapper;
    private DormStudentMapper dormStudentMapper;
    private StudentMapper studentMapper;
    private DormAssignmentServiceImpl service;

    @BeforeEach
    void setUp() {
        assignmentMapper = mock(DormAssignmentMapper.class);
        transferMapper = mock(DormTransferRequestMapper.class);
        bedMapper = mock(DormBedMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        dormStudentMapper = mock(DormStudentMapper.class);
        studentMapper = mock(StudentMapper.class);
        service = new DormAssignmentServiceImpl(assignmentMapper, transferMapper, bedMapper,
                roomMapper, buildingMapper, dormStudentMapper, studentMapper);
    }

    private Student student(int status, int gender) {
        Student student = new Student();
        student.setId(9L);
        student.setStudentNo("20240001");
        student.setName("王浩然");
        student.setGender(gender);
        student.setClazzId(3L);
        student.setStatus(status);
        return student;
    }

    private DormBed bed(Long id, Long roomId, int status) {
        DormBed bed = new DormBed();
        bed.setId(id);
        bed.setRoomId(roomId);
        bed.setBedNo("1");
        bed.setStatus(status);
        return bed;
    }

    private DormRoom room(int capacity) {
        DormRoom room = new DormRoom();
        room.setId(30L);
        room.setBuildingId(1L);
        room.setRoomNo("101");
        room.setFloor(1);
        room.setCapacity(capacity);
        room.setGender(1);
        room.setStatus(1);
        return room;
    }

    private DormBuilding building() {
        DormBuilding building = new DormBuilding();
        building.setId(1L);
        building.setBuildingNo("B01");
        building.setName("一号楼");
        building.setGender(1);
        building.setFloors(6);
        building.setStatus(1);
        return building;
    }

    private void stubAssignable(int occupied, long activeCount) {
        when(studentMapper.lockById(9L)).thenReturn(9L);
        when(studentMapper.selectById(9L)).thenReturn(student(1, 1));
        when(bedMapper.selectById(20L)).thenReturn(bed(20L, 30L, 0));
        when(roomMapper.selectById(30L)).thenReturn(room(4));
        when(buildingMapper.lockById(1L)).thenReturn(building());
        when(roomMapper.lockById(30L)).thenReturn(room(4));
        when(bedMapper.lockById(20L)).thenReturn(bed(20L, 30L, 0));
        when(bedMapper.countOccupiedByRoom(30L)).thenReturn((long) occupied);
        when(assignmentMapper.countActiveByStudent(9L)).thenReturn(activeCount);
    }

    @Test
    void notEnrolledStudentRejected() {
        when(studentMapper.lockById(9L)).thenReturn(9L);
        when(studentMapper.selectById(9L)).thenReturn(student(2, 1));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.assign(new DormAssignmentDTO(9L, 20L)));
        assertEquals(409, ex.getCode());
        assertEquals("仅在读学生可分配宿舍", ex.getMessage());
    }

    @Test
    void genderMismatchRejected() {
        stubAssignable(0, 0);
        when(studentMapper.selectById(9L)).thenReturn(student(1, 2));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.assign(new DormAssignmentDTO(9L, 20L)));
        assertEquals(409, ex.getCode());
        assertEquals("学生性别与房间性别不一致", ex.getMessage());
    }

    @Test
    void alreadyAssignedRejected() {
        stubAssignable(0, 1);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.assign(new DormAssignmentDTO(9L, 20L)));
        assertEquals(409, ex.getCode());
        assertEquals("该学生已有在住床位", ex.getMessage());
    }

    @Test
    void fullRoomRejected() {
        stubAssignable(4, 0);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.assign(new DormAssignmentDTO(9L, 20L)));
        assertEquals(409, ex.getCode());
        assertEquals("该房间床位已满", ex.getMessage());
    }

    @Test
    void successfulAssignmentWritesRecordAndOccupiesBed() {
        stubAssignable(0, 0);
        when(bedMapper.updateStatusIf(20L, 1, 0)).thenReturn(1);
        when(dormStudentMapper.selectStudentForHistory(9L)).thenReturn(Map.of("clazz_name", "计算机2401班"));

        var vo = service.assign(new DormAssignmentDTO(9L, 20L));

        assertNotNull(vo);
        assertEquals(9L, vo.studentId());
        assertEquals("B01-101-1", vo.bedLabel());
        verify(assignmentMapper).insert(any(DormAssignment.class));
        verify(bedMapper).updateStatusIf(20L, 1, 0);
    }

    @Test
    void checkoutNonActiveRejected() {
        DormAssignment snapshot = new DormAssignment();
        snapshot.setId(7L);
        snapshot.setStudentId(9L);
        snapshot.setStatus(1);
        DormAssignment locked = new DormAssignment();
        locked.setId(7L);
        locked.setStudentId(9L);
        locked.setStatus(2);
        when(assignmentMapper.selectById(7L)).thenReturn(snapshot);
        when(transferMapper.lockPendingByStudent(9L)).thenReturn(List.of());
        when(assignmentMapper.lockById(7L)).thenReturn(locked);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.checkout(7L));
        assertEquals(409, ex.getCode());
        assertEquals("该住宿记录不在住，无法退宿", ex.getMessage());
    }
}
