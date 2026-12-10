package com.example.student.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.student.dto.TeacherDTO;
import com.example.student.entity.Teacher;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.TeacherVO;

import java.util.List;

public interface TeacherService extends IService<Teacher> {

    PageResult<TeacherVO> pageQuery(long page, long size, String keyword, String department);

    TeacherVO detail(Long id);

    TeacherVO create(TeacherDTO dto);

    TeacherVO update(Long id, TeacherDTO dto);

    void delete(Long id);

    List<OptionVO> options();
}
