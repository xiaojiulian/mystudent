package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.entity.DormAssignment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface DormAssignmentMapper extends BaseMapper<DormAssignment> {

    @Select("SELECT * FROM dorm_assignment WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    DormAssignment lockById(@Param("id") Long id);

    @Select("SELECT * FROM dorm_assignment WHERE student_id = #{studentId} AND deleted = 0 "
            + "AND status = 1 LIMIT 1")
    DormAssignment selectActiveByStudentId(@Param("studentId") Long studentId);

    @Select("SELECT * FROM dorm_assignment WHERE student_id = #{studentId} AND deleted = 0 "
            + "AND status = 1 LIMIT 1 FOR UPDATE")
    DormAssignment lockActiveByStudentId(@Param("studentId") Long studentId);

    @Select("SELECT COUNT(*) FROM dorm_assignment WHERE student_id = #{studentId} "
            + "AND deleted = 0 AND status = 1")
    long countActiveByStudent(@Param("studentId") Long studentId);

    @Select("SELECT COUNT(*) FROM dorm_assignment WHERE room_id = #{roomId} "
            + "AND deleted = 0 AND status = 1")
    long countActiveByRoom(@Param("roomId") Long roomId);

    @Select("SELECT COUNT(*) FROM dorm_assignment WHERE building_id = #{buildingId} "
            + "AND deleted = 0 AND status = 1")
    long countActiveByBuilding(@Param("buildingId") Long buildingId);

    @Select("SELECT COUNT(*) FROM dorm_assignment WHERE bed_id = #{bedId} "
            + "AND deleted = 0 AND status = 1")
    long countActiveByBed(@Param("bedId") Long bedId);

    /**
     * 住宿记录分页读模型。
     * live=true（status=1 在住）：维度表过滤 deleted=0；否则（历史）不过滤，保证逻辑删除后仍可追溯（D-06）。
     */
    @Select("""
            <script>
            SELECT a.id, a.student_id, s.student_no, s.name AS student_name, s.gender,
                   s.clazz_id, c.class_name AS clazz_name, s.deleted AS student_deleted,
                   a.building_id, b.building_no, b.name AS building_name,
                   a.room_id, r.room_no, a.bed_id, bd.bed_no,
                   a.check_in_at, a.check_out_at, a.status, a.operator_name, a.created_at
            FROM dorm_assignment a
            JOIN student s ON s.id = a.student_id
            LEFT JOIN clazz c ON c.id = s.clazz_id
            JOIN dorm_building b ON b.id = a.building_id
            JOIN dorm_room r ON r.id = a.room_id
            JOIN dorm_bed bd ON bd.id = a.bed_id
            WHERE a.deleted = 0
              <if test="status != null"> AND a.status = #{status}</if>
              <if test="live">
                AND s.deleted = 0
                AND (c.id IS NULL OR c.deleted = 0)
                AND b.deleted = 0 AND r.deleted = 0 AND bd.deleted = 0
              </if>
              <if test="studentKeyword != null and studentKeyword != ''">
                AND (s.student_no LIKE CONCAT('%', #{studentKeyword}, '%')
                     OR s.name LIKE CONCAT('%', #{studentKeyword}, '%'))
              </if>
              <if test="buildingId != null"> AND a.building_id = #{buildingId}</if>
              <if test="roomId != null"> AND a.room_id = #{roomId}</if>
            ORDER BY a.check_in_at DESC, a.id DESC
            </script>
            """)
    IPage<Map<String, Object>> pageAssignments(Page<Map<String, Object>> page,
                                               @Param("studentKeyword") String studentKeyword,
                                               @Param("buildingId") Long buildingId,
                                               @Param("roomId") Long roomId,
                                               @Param("status") Integer status,
                                               @Param("live") boolean live);

    /** 学生住宿历史（维度表不过滤 deleted，D-06）。 */
    @Select("""
            SELECT a.id, a.student_id, s.student_no, s.name AS student_name, s.gender,
                   s.clazz_id, c.class_name AS clazz_name, s.deleted AS student_deleted,
                   a.building_id, b.building_no, b.name AS building_name,
                   a.room_id, r.room_no, a.bed_id, bd.bed_no,
                   a.check_in_at, a.check_out_at, a.status, a.operator_name, a.created_at
            FROM dorm_assignment a
            JOIN student s ON s.id = a.student_id
            LEFT JOIN clazz c ON c.id = s.clazz_id
            JOIN dorm_building b ON b.id = a.building_id
            JOIN dorm_room r ON r.id = a.room_id
            JOIN dorm_bed bd ON bd.id = a.bed_id
            WHERE a.deleted = 0 AND a.student_id = #{studentId}
            ORDER BY a.check_in_at DESC, a.id DESC
            """)
    List<Map<String, Object>> listByStudentHistory(@Param("studentId") Long studentId);
}
