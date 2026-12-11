package com.example.student.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.student.dto.ScoreDTO;
import com.example.student.entity.Score;
import com.example.student.vo.PageResult;
import com.example.student.vo.ScoreLogVO;
import com.example.student.vo.ScoreReportVO;
import com.example.student.vo.ScoreStatsVO;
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

    /** 成绩统计（均分 / 及格率 / 分段 / 排名，FR-STAT-03）。 */
    ScoreStatsVO stats(Long courseId, Long clazzId, String examTerm);

    /** 成绩变更留痕（BR-4）。 */
    List<ScoreLogVO> logs(Long scoreId);

    /** 学生本人成绩与 GPA（仅 STUDENT）。 */
    ScoreReportVO me();
}
