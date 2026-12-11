package com.example.student.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.student.dto.StudentDTO;
import com.example.student.entity.Student;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.StudentVO;

import java.util.List;

public interface StudentService extends IService<Student> {

    PageResult<StudentVO> pageQuery(long page, long size, String keyword, Long clazzId, Integer status);

    StudentVO detail(Long id);

    StudentVO create(StudentDTO dto);

    StudentVO update(Long id, StudentDTO dto);

    void delete(Long id);

    List<OptionVO> options(String keyword);

    /** 学生本人档案（仅 STUDENT，仅本人）。 */
    StudentVO me();

    /** 导出：与列表同筛选条件、同数据范围的全量数据。 */
    List<StudentVO> exportData(String keyword, Long clazzId, Integer status);
}
