package com.example.student.service.impl;

import com.example.student.dto.DormBuildingDTO;
import com.example.student.entity.DormBuilding;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.DormBuildingMapper;
import com.example.student.mapper.DormRoomMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 楼栋关键校验（AC-01/AC-02/AC-04/AC-16）。 */
class DormBuildingServiceImplTest {

    private DormBuildingMapper buildingMapper;
    private DormRoomMapper roomMapper;
    private DormAssignmentMapper assignmentMapper;
    private DormBuildingServiceImpl service;

    @BeforeEach
    void setUp() {
        buildingMapper = mock(DormBuildingMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        assignmentMapper = mock(DormAssignmentMapper.class);
        service = new DormBuildingServiceImpl(buildingMapper, roomMapper, assignmentMapper);
    }

    private DormBuilding building(Long id, int gender) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setBuildingNo("B01");
        building.setName("一号楼");
        building.setGender(gender);
        building.setFloors(6);
        building.setStatus(1);
        return building;
    }

    @Test
    void duplicateBuildingNoRejected() {
        when(buildingMapper.selectCount(any())).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(new DormBuildingDTO("B01", "一号楼", 1, 6, null)));
        assertEquals(409, ex.getCode());
        assertEquals("楼栋编号已存在", ex.getMessage());
    }

    @Test
    void genderChangeRejectedWhenRoomsExist() {
        when(buildingMapper.lockById(1L)).thenReturn(building(1L, 1));
        when(buildingMapper.selectCount(any())).thenReturn(0L);
        when(roomMapper.selectCount(any())).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(1L, new DormBuildingDTO("B01", "一号楼", 2, 6, null)));
        assertEquals(409, ex.getCode());
        assertEquals("该楼栋下已有房间，不能修改楼栋性别", ex.getMessage());
        verify(buildingMapper).lockById(1L);
    }

    @Test
    void floorsCannotBeLowerThanExistingRoomFloor() {
        when(buildingMapper.lockById(1L)).thenReturn(building(1L, 1));
        when(buildingMapper.selectCount(any())).thenReturn(0L);
        when(roomMapper.selectCount(any())).thenReturn(0L);
        when(roomMapper.maxFloorByBuilding(1L)).thenReturn(5);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(1L, new DormBuildingDTO("B01", "一号楼", 1, 4, null)));
        assertEquals(409, ex.getCode());
        assertEquals("楼栋层数不能小于已有房间的楼层", ex.getMessage());
    }

    @Test
    void disableRejectedWhenActiveStudentsExist() {
        when(buildingMapper.lockById(1L)).thenReturn(building(1L, 1));
        when(assignmentMapper.countActiveByBuilding(1L)).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.setStatus(1L, 0));
        assertEquals(409, ex.getCode());
        assertEquals("该楼栋仍有在住学生，无法停用", ex.getMessage());
    }

    @Test
    void deleteRejectedWhenRoomsExist() {
        when(buildingMapper.lockById(1L)).thenReturn(building(1L, 1));
        when(roomMapper.selectCount(any())).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(1L));
        assertEquals(409, ex.getCode());
        assertEquals("该楼栋下仍有房间，无法删除", ex.getMessage());
    }
}
