package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Score;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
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

    /**
     * 成绩统计汇总（均分 / 及格率口径的唯一来源）：sumScore / total / passed。
     */
    @Select("""
            <script>
            SELECT COUNT(*)                                                  AS total,
                   COALESCE(SUM(score), 0)                                   AS sum_score,
                   COALESCE(SUM(CASE WHEN score &gt;= 60 THEN 1 ELSE 0 END), 0) AS passed
            FROM score
            WHERE deleted = 0
              <if test="studentId != null"> AND student_id = #{studentId} </if>
              <if test="courseId != null"> AND course_id = #{courseId} </if>
              <if test="examTerm != null and examTerm != ''"> AND exam_term = #{examTerm} </if>
              <if test="clazzId != null"> AND student_id IN (SELECT id FROM student WHERE deleted = 0 AND clazz_id = #{clazzId}) </if>
              <if test="courseIds != null"> AND course_id IN
                  <foreach collection="courseIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
            </script>
            """)
    Map<String, Object> summary(@Param("studentId") Long studentId,
                                @Param("courseId") Long courseId,
                                @Param("clazzId") Long clazzId,
                                @Param("examTerm") String examTerm,
                                @Param("courseIds") List<Long> courseIds);

    /**
     * 分数段分布（可按课程 / 班级 / 学期过滤）。
     */
    @Select("""
            <script>
            SELECT CASE
                       WHEN score &gt;= 90 THEN '90-100'
                       WHEN score &gt;= 80 THEN '80-89'
                       WHEN score &gt;= 70 THEN '70-79'
                       WHEN score &gt;= 60 THEN '60-69'
                       ELSE '0-59'
                   END AS name,
                   COUNT(*) AS value
            FROM score
            WHERE deleted = 0
              <if test="courseId != null"> AND course_id = #{courseId} </if>
              <if test="examTerm != null and examTerm != ''"> AND exam_term = #{examTerm} </if>
              <if test="clazzId != null"> AND student_id IN (SELECT id FROM student WHERE deleted = 0 AND clazz_id = #{clazzId}) </if>
              <if test="courseIds != null"> AND course_id IN
                  <foreach collection="courseIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
            GROUP BY name
            </script>
            """)
    List<Map<String, Object>> statsDistribution(@Param("courseId") Long courseId,
                                                @Param("clazzId") Long clazzId,
                                                @Param("examTerm") String examTerm,
                                                @Param("courseIds") List<Long> courseIds);

    /**
     * 排名明细（同课程 / 同班级按分数降序）。
     */
    @Select("""
            <script>
            SELECT s.student_id AS student_id, s.score AS score
            FROM score s
            WHERE s.deleted = 0
              <if test="courseId != null"> AND s.course_id = #{courseId} </if>
              <if test="examTerm != null and examTerm != ''"> AND s.exam_term = #{examTerm} </if>
              <if test="clazzId != null"> AND s.student_id IN (SELECT id FROM student WHERE deleted = 0 AND clazz_id = #{clazzId}) </if>
              <if test="courseIds != null"> AND s.course_id IN
                  <foreach collection="courseIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
            ORDER BY s.score DESC
            </script>
            """)
    List<Map<String, Object>> ranking(@Param("courseId") Long courseId,
                                      @Param("clazzId") Long clazzId,
                                      @Param("examTerm") String examTerm,
                                      @Param("courseIds") List<Long> courseIds);
}
