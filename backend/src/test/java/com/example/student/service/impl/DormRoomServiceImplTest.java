package com.example.student.service.impl;

import com.example.student.dto.DormRoomDTO;
import com.example.student.entity.DormBuilding;
import com.example.student.entity.DormRoom;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBedMapper;
import com.example.student.mapper.DormBuildingMapper;
import com.example.student.mapper.DormRoomMapper;
import com.example.student.service.DormBedService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 房间关键校验（AC-02/AC-04/AC-16）。 */
class DormRoomServiceImplTest {

    private DormRoomMapper roomMapper;
    private DormBuildingMapper buildingMapper;
    private DormBedMapper bedMapper;
    private DormAssignmentMapper assignmentMapper;
    private DormRoomServiceImpl service;

    @BeforeEach
    void setUp() {
        roomMapper = mock(DormRoomMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        bedMapper = mock(DormBedMapper.class);
        assignmentMapper = mock(DormAssignmentMapper.class);
        service = new DormRoomServiceImpl(roomMapper, buildingMapper, bedMapper,
                mock(DormBedService.class), assignmentMapper);
    }

    private DormRoom room(Long id, Long buildingId, int capacity) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setBuildingId(buildingId);
        room.setRoomNo("101");
        room.setFloor(1);
        room.setCapacity(capacity);
        room.setGender(1);
        room.setStatus(1);
        return room;
    }

    private DormBuilding building(Long id) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setBuildingNo("B01");
        building.setName("一号楼");
        building.setGender(1);
        building.setFloors(6);
        building.setStatus(1);
        return building;
    }

    @Test
    void capacityCannotBeLowerThanOccupiedBeds() {
        when(roomMapper.selectById(1L)).thenReturn(room(1L, 1L, 4));
        when(buildingMapper.lockById(1L)).thenReturn(building(1L));
        when(roomMapper.lockById(1L)).thenReturn(room(1L, 1L, 4));
        when(roomMapper.selectCount(any())).thenReturn(0L);
        when(bedMapper.countOccupiedByRoom(1L)).thenReturn(3L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(1L, new DormRoomDTO(1L, "101", 1, 2, null)));
        assertEquals(409, ex.getCode());
        assertEquals("容量不能小于当前已住人数", ex.getMessage());
        verify(buildingMapper).lockById(1L);
        verify(roomMapper).lockById(1L);
    }

    @Test
    void buildingCannotBeChanged() {
        when(roomMapper.selectById(1L)).thenReturn(room(1L, 1L, 4));
        when(buildingMapper.lockById(1L)).thenReturn(building(1L));
        when(roomMapper.lockById(1L)).thenReturn(room(1L, 1L, 4));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(1L, new DormRoomDTO(2L, "101", 1, 4, null)));
        assertEquals(409, ex.getCode());
        assertEquals("房间所属楼栋不可变更", ex.getMessage());
    }

    @Test
    void floorCannotExceedBuildingFloors() {
        when(buildingMapper.lockById(1L)).thenReturn(building(1L));
        when(roomMapper.selectCount(any())).thenReturn(0L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormRoomDTO(1L, "101", 9, 4, null)));
        assertEquals(409, ex.getCode());
        assertEquals("楼层超出楼栋层数", ex.getMessage());
    }

    @Test
    void deleteRejectedWhenBedsExist() {
        when(roomMapper.lockById(1L)).thenReturn(room(1L, 1L, 4));
        when(bedMapper.selectCount(any())).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(1L));
        assertEquals(409, ex.getCode());
        assertEquals("该房间下仍有床位，无法删除", ex.getMessage());
    }

    @Test
    void disableRejectedWhenActiveStudentsExist() {
        when(roomMapper.lockById(1L)).thenReturn(room(1L, 1L, 4));
        when(assignmentMapper.countActiveByRoom(1L)).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.setStatus(1L, 0));
        assertEquals(409, ex.getCode());
        assertEquals("该房间仍有在住学生，无法停用或删除", ex.getMessage());
    }
}
