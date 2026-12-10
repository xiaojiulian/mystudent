package com.example.student.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.student.dto.ScoreDTO;
import com.example.student.entity.Score;
import com.example.student.vo.PageResult;
import com.example.student.vo.ScoreVO;

import java.util.List;

public interface ScoreService extends IService<Score> {

    PageResult<ScoreVO> pageQuery(long page, long size, String keyword, Long courseId,
                                  String examTerm, Long clazzId);

    ScoreVO create(ScoreDTO dto);

    ScoreVO update(Long id, ScoreDTO dto);

    void delete(Long id);

    List<ScoreVO> byStudent(Long studentId);

    List<String> terms();
}
