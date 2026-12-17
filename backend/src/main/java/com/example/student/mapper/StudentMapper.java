package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Student;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface StudentMapper extends BaseMapper<Student> {

    /**
     * 各班学生人数（看板柱状图 / 班级列表 studentCount）。与 D-5 学生总数同口径：未删除且状态 ∈ {在读, 休学}。
     * clazzIds 非空时仅统计指定班级（教师范围）。
     * 注意：别名一律 snake_case —— MySQL 保留列标签大小写，H2（DATABASE_TO_LOWER）会小写化，
     * 取值方（ClazzServiceImpl / DashboardService）按同一键读取，避免受测环境键名不匹配。
     */
    @Select("""
            <script>
            SELECT c.id AS clazz_id, c.class_name AS name, COUNT(s.id) AS value
            FROM clazz c
            LEFT JOIN student s ON s.clazz_id = c.id AND s.deleted = 0 AND s.status IN (1, 2)
            WHERE c.deleted = 0
              <if test="clazzIds != null"> AND c.id IN
                  <foreach collection="clazzIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
            GROUP BY c.id, c.class_name
            ORDER BY value DESC, c.id
            </script>
            """)
    List<Map<String, Object>> countByClazz(@Param("clazzIds") List<Long> clazzIds);

    /**
     * 锁定学生行（分配 / 删除学生的并发互斥，D-15b / R-14）。
     * 返回 null 表示学生不存在或已逻辑删除。
     */
    @Select("SELECT id FROM student WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    Long lockById(@Param("id") Long id);

    /**
     * 学生总数（D-5）：未删除且状态 ∈ {在读, 休学}。
     */
    @Select("SELECT COUNT(*) FROM student WHERE deleted = 0 AND status IN (1, 2)")
    long countActive();

    /**
     * 指定班级集合内的学生数（教师看板范围）。
     */
    @Select("""
            <script>
            SELECT COUNT(*) FROM student
            WHERE deleted = 0 AND status IN (1, 2)
              <if test="clazzIds != null"> AND clazz_id IN
                  <foreach collection="clazzIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
            </script>
            """)
    long countActiveInClazzes(@Param("clazzIds") List<Long> clazzIds);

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
