package com.example.student.service;

import com.example.student.dto.DormTransferCreateDTO;
import com.example.student.dto.DormTransferDecisionDTO;
import com.example.student.vo.DormTransferVO;
import com.example.student.vo.PageResult;

public interface DormTransferService {

    PageResult<DormTransferVO> pageQuery(long page, long size, Integer status,
                                         String studentKeyword, Long studentId);

    DormTransferVO create(DormTransferCreateDTO dto);

    void approve(Long id, DormTransferDecisionDTO dto);

    void reject(Long id, DormTransferDecisionDTO dto);

    void cancel(Long id);
}
