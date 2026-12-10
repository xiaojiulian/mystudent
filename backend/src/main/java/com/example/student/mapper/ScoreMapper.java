package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Score;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface ScoreMapper extends BaseMapper<Score> {

    @Select("SELECT COUNT(*) FROM score WHERE deleted = 0")
    long countAll();

    @Select("SELECT COALESCE(AVG(score), 0) FROM score WHERE deleted = 0")
    BigDecimal averageScore();

    @Select("SELECT COUNT(*) FROM score WHERE deleted = 0 AND score >= 60")
    long countPassed();

    /**
     * 成绩分段分布（看板柱状图）。
     */
    @Select("""
            SELECT CASE
                       WHEN score >= 90 THEN '90-100'
                       WHEN score >= 80 THEN '80-89'
                       WHEN score >= 70 THEN '70-79'
                       WHEN score >= 60 THEN '60-69'
                       ELSE '0-59'
                   END AS name,
                   COUNT(*) AS value
            FROM score
            WHERE deleted = 0
            GROUP BY name
            """)
    List<Map<String, Object>> scoreDistribution();
}
