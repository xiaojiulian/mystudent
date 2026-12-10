package com.example.student.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.student.dto.CourseDTO;
import com.example.student.entity.Course;
import com.example.student.vo.CourseVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;

import java.util.List;

public interface CourseService extends IService<Course> {

    PageResult<CourseVO> pageQuery(long page, long size, String keyword, String semester,
                                   Long teacherId, Integer courseType);

    CourseVO detail(Long id);

    CourseVO create(CourseDTO dto);

    CourseVO update(Long id, CourseDTO dto);

    void delete(Long id);

    List<OptionVO> options();
}
