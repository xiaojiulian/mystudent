package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Student;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface StudentMapper extends BaseMapper<Student> {

    /**
     * 各班学生人数（看板柱状图）。
     */
    @Select("""
            SELECT c.id AS clazzId, c.class_name AS name, COUNT(s.id) AS value
            FROM clazz c
            LEFT JOIN student s ON s.clazz_id = c.id AND s.deleted = 0
            WHERE c.deleted = 0
            GROUP BY c.id, c.class_name
            ORDER BY value DESC, c.id
            """)
    List<Map<String, Object>> countByClazz();

    /**
     * 按入学年份统计学生人数（看板趋势图）。
     */
    @Select("""
            SELECT YEAR(enrollment_date) AS name, COUNT(*) AS value
            FROM student
            WHERE deleted = 0 AND enrollment_date IS NOT NULL
            GROUP BY YEAR(enrollment_date)
            ORDER BY name
            """)
    List<Map<String, Object>> countByEnrollmentYear();
}
