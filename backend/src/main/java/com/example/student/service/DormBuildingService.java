package com.example.student.service;

import com.example.student.dto.DormBuildingDTO;
import com.example.student.vo.DormBuildingVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;

import java.util.List;

public interface DormBuildingService {

    PageResult<DormBuildingVO> pageQuery(long page, long size, String keyword, Integer gender, Integer status);

    List<OptionVO> options(Integer gender);

    DormBuildingVO detail(Long id);

    DormBuildingVO create(DormBuildingDTO dto);

    DormBuildingVO update(Long id, DormBuildingDTO dto);

    void setStatus(Long id, Integer status);

    void delete(Long id);
}
