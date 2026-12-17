package com.example.student.service;

import com.example.student.dto.DormBedCreateDTO;
import com.example.student.dto.DormBedUpdateDTO;
import com.example.student.vo.DormBedVO;

import java.util.List;

public interface DormBedService {

    List<DormBedVO> list(Long roomId, boolean onlyFree);

    DormBedVO create(DormBedCreateDTO dto);

    DormBedVO update(Long id, DormBedUpdateDTO dto);

    void setStatus(Long id, Integer status);

    void delete(Long id);
}
