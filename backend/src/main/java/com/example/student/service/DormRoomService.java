package com.example.student.service;

import com.example.student.dto.DormRoomDTO;
import com.example.student.vo.DormRoomDetailVO;
import com.example.student.vo.DormRoomVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;

import java.util.List;

public interface DormRoomService {

    PageResult<DormRoomVO> pageQuery(long page, long size, Long buildingId, Integer floor,
                                     Integer status, String keyword);

    List<OptionVO> options(Long buildingId, boolean onlyAvailable);

    DormRoomDetailVO detail(Long id);

    DormRoomVO create(DormRoomDTO dto);

    DormRoomVO update(Long id, DormRoomDTO dto);

    void setStatus(Long id, Integer status);

    void delete(Long id);
}
