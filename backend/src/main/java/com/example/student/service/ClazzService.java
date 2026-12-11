package com.example.student.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.student.dto.ClazzDTO;
import com.example.student.entity.Clazz;
import com.example.student.vo.ClazzVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.StudentVO;

import java.util.List;

public interface ClazzService extends IService<Clazz> {

    PageResult<ClazzVO> pageQuery(long page, long size, String keyword, Integer grade);

    ClazzVO detail(Long id);

    ClazzVO create(ClazzDTO dto);

    ClazzVO update(Long id, ClazzDTO dto);

    void delete(Long id);

    List<OptionVO> options();

    /** 分班 / 调班：把学生批量调整到指定班级（仅 ADMIN）。 */
    int assign(Long clazzId, List<Long> studentIds);

    /** 班级学生名单。 */
    List<StudentVO> students(Long clazzId);
}
