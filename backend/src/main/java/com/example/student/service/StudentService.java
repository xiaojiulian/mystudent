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
}
