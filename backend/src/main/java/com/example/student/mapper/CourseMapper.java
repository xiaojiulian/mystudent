package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    /**
     * 必修/选修课程数量（看板饼图）。
     */
    @Select("""
            SELECT CASE course_type WHEN 1 THEN '必修' ELSE '选修' END AS name, COUNT(*) AS value
            FROM course
            WHERE deleted = 0
            GROUP BY course_type
            """)
    List<Map<String, Object>> countByType();
}
