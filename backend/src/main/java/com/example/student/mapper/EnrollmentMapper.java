package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Enrollment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface EnrollmentMapper extends BaseMapper<Enrollment> {

    /**
     * 课程生效选课数（status=1 已选，未删除）。用于容量校验与已选数展示（§9.5 派生）。
     */
    @Select("SELECT COUNT(*) FROM enrollment WHERE deleted = 0 AND status = 1 AND course_id = #{courseId}")
    long countActiveByCourse(@Param("courseId") Long courseId);

    /**
     * 学生已选且未退的课程 id 集合计数。
     */
    @Select("SELECT COUNT(*) FROM enrollment WHERE deleted = 0 AND status = 1 AND student_id = #{studentId}")
    long countActiveByStudent(@Param("studentId") Long studentId);
}
