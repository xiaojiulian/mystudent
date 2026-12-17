package com.example.student.service;

import com.example.student.dto.DormAssignmentDTO;
import com.example.student.vo.DormAssignmentVO;
import com.example.student.vo.DormInResidenceOptionVO;
import com.example.student.vo.DormStudentAssignVO;
import com.example.student.vo.DormStudentHistoryVO;
import com.example.student.vo.PageResult;

import java.util.List;

public interface DormAssignmentService {

    PageResult<DormStudentAssignVO> pageAvailableStudents(long page, long size, String keyword,
                                                          Long clazzId, boolean onlyUnassigned);

    List<DormInResidenceOptionVO> inResidenceStudents(String keyword);

    PageResult<DormAssignmentVO> pageAssignments(long page, long size, String studentKeyword,
                                                 Long buildingId, Long roomId, Integer status);

    DormAssignmentVO assign(DormAssignmentDTO dto);

    void checkout(Long assignmentId);

    DormStudentHistoryVO studentHistory(Long studentId);
}
