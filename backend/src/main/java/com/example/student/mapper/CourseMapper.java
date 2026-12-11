package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    /**
     * 必修/选修课程数量（看板饼图）。courseIds 非空时仅统计指定课程（教师范围）。
     */
    @Select("""
            <script>
            SELECT CASE course_type WHEN 1 THEN '必修' ELSE '选修' END AS name, COUNT(*) AS value
            FROM course
            WHERE deleted = 0
              <if test="courseIds != null"> AND id IN
                  <foreach collection="courseIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
            GROUP BY course_type
            </script>
            """)
    List<Map<String, Object>> countByType(@Param("courseIds") List<Long> courseIds);

    /**
     * 锁定课程行（并发选课容量控制，BD-4：行锁 + 唯一索引）。
     */
    @Select("SELECT id FROM course WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    Long lockById(@Param("id") Long id);
}
