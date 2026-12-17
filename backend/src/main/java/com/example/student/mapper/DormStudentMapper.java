package com.example.student.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 宿舍模块的学生只读查询（不继承 BaseMapper）。
 * 实时/历史口径在此区分：实时视图过滤 deleted=0；历史存在性检查不过滤 deleted（R-15）。
 */
@Mapper
public interface DormStudentMapper {

    /** 在读学生分页（分配页）；onlyUnassigned=true 时仅返回无在住记录的学生。 */
    @Select("""
            <script>
            SELECT s.id AS student_id, s.student_no, s.name AS student_name, s.gender,
                   s.clazz_id, c.class_name AS clazz_name, s.status AS student_status,
                   a.id AS assignment_id, a.bed_id,
                   b.building_no, r.room_no, bd.bed_no
            FROM student s
            LEFT JOIN clazz c ON c.id = s.clazz_id AND c.deleted = 0
            LEFT JOIN dorm_assignment a ON a.student_id = s.id AND a.deleted = 0 AND a.status = 1
            LEFT JOIN dorm_bed bd ON bd.id = a.bed_id
            LEFT JOIN dorm_room r ON r.id = bd.room_id
            LEFT JOIN dorm_building b ON b.id = r.building_id
            WHERE s.deleted = 0 AND s.status = 1
              <if test="keyword != null and keyword != ''">
                AND (s.student_no LIKE CONCAT('%', #{keyword}, '%')
                     OR s.name LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="clazzId != null"> AND s.clazz_id = #{clazzId}</if>
              <if test="onlyUnassigned"> AND a.id IS NULL</if>
            ORDER BY s.student_no, s.id
            </script>
            """)
    IPage<Map<String, Object>> pageAvailableStudents(Page<Map<String, Object>> page,
                                                     @Param("keyword") String keyword,
                                                     @Param("clazzId") Long clazzId,
                                                     @Param("onlyUnassigned") boolean onlyUnassigned);

    /** 在住学生下拉（keyword 必填，最多 20 条）。 */
    @Select("""
            SELECT s.id AS student_id, s.student_no, s.name AS student_name, c.class_name AS clazz_name,
                   s.gender, a.bed_id, b.building_no, r.room_no, bd.bed_no
            FROM dorm_assignment a
            JOIN student s ON s.id = a.student_id AND s.deleted = 0
            LEFT JOIN clazz c ON c.id = s.clazz_id AND c.deleted = 0
            JOIN dorm_bed bd ON bd.id = a.bed_id
            JOIN dorm_room r ON r.id = bd.room_id
            JOIN dorm_building b ON b.id = r.building_id
            WHERE a.deleted = 0 AND a.status = 1
              AND (s.student_no LIKE CONCAT('%', #{keyword}, '%')
                   OR s.name LIKE CONCAT('%', #{keyword}, '%')
                   OR c.class_name LIKE CONCAT('%', #{keyword}, '%'))
            ORDER BY s.student_no
            LIMIT 20
            """)
    List<Map<String, Object>> listInResidenceStudents(@Param("keyword") String keyword);

    /** 学生是否存在（不过滤 deleted：已逻辑删除学生的历史仍可查，R-15）。 */
    @Select("SELECT COUNT(*) FROM student WHERE id = #{studentId}")
    long countStudentAnyDeleted(@Param("studentId") Long studentId);

    /** 学生信息（历史口径：不过滤 deleted）。 */
    @Select("""
            SELECT s.id AS student_id, s.student_no, s.name AS student_name, s.gender,
                   s.clazz_id, c.class_name AS clazz_name, s.status AS student_status,
                   s.deleted AS student_deleted
            FROM student s
            LEFT JOIN clazz c ON c.id = s.clazz_id
            WHERE s.id = #{studentId}
            """)
    Map<String, Object> selectStudentForHistory(@Param("studentId") Long studentId);
}
