package com.example.student.service.impl;

import com.example.student.dto.DormBedCreateDTO;
import com.example.student.dto.DormBedUpdateDTO;
import com.example.student.entity.DormBed;
import com.example.student.entity.DormRoom;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBedMapper;
import com.example.student.mapper.DormRoomMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 床位关键校验（AC-03/AC-04/AC-16，D-21）。 */
class DormBedServiceImplTest {

    private DormBedMapper bedMapper;
    private DormRoomMapper roomMapper;
    private DormAssignmentMapper assignmentMapper;
    private DormBedServiceImpl service;

    @BeforeEach
    void setUp() {
        bedMapper = mock(DormBedMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        assignmentMapper = mock(DormAssignmentMapper.class);
        service = new DormBedServiceImpl(bedMapper, roomMapper, assignmentMapper);
    }

    private DormBed bed(Long id, Long roomId, int status) {
        DormBed bed = new DormBed();
        bed.setId(id);
        bed.setRoomId(roomId);
        bed.setBedNo("1");
        bed.setStatus(status);
        return bed;
    }

    private DormRoom room(Long id, int capacity) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setBuildingId(1L);
        room.setRoomNo("101");
        room.setFloor(1);
        room.setCapacity(capacity);
        room.setGender(1);
        room.setStatus(1);
        return room;
    }

    @Test
    void occupiedBedCannotRename() {
        when(bedMapper.selectById(1L)).thenReturn(bed(1L, 10L, 1));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(1L, new DormBedUpdateDTO("2")));
        assertEquals(409, ex.getCode());
        assertEquals("床位已占用，不可修改床号", ex.getMessage());
        verify(bedMapper, never()).updateById(any());
    }

    @Test
    void statusOccupiedCannotBeSetManually() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.setStatus(1L, 1));
        assertEquals(400, ex.getCode());
        assertEquals("床位占用状态由分配流程维护", ex.getMessage());
    }

    @Test
    void cannotCreateBeyondCapacity() {
        when(roomMapper.lockById(10L)).thenReturn(room(10L, 2));
        when(bedMapper.selectCount(any())).thenReturn(0L);
        when(bedMapper.countByRoom(10L)).thenReturn(2L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormBedCreateDTO(10L, "3")));
        assertEquals(409, ex.getCode());
        assertEquals("床位数量已达房间容量", ex.getMessage());
        verify(roomMapper).lockById(10L);
    }

    @Test
    void deleteRejectedWhenActiveStudentExists() {
        when(bedMapper.lockById(1L)).thenReturn(bed(1L, 10L, 1));
        when(assignmentMapper.countActiveByBed(1L)).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(1L));
        assertEquals(409, ex.getCode());
        assertEquals("该床位仍有在住学生，无法停用或删除", ex.getMessage());
    }
}
