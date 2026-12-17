package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.DormBed;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface DormBedMapper extends BaseMapper<DormBed> {

    @Select("SELECT * FROM dorm_bed WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    DormBed lockById(@Param("id") Long id);

    /** 房间床位网格（实时视图）：含当前在住学生姓名/学号/班级。 */
    @Select("""
            <script>
            SELECT bd.id, bd.room_id, bd.bed_no, bd.status,
                   a.id AS assignment_id, s.id AS student_id, s.student_no,
                   s.name AS student_name, c.class_name AS clazz_name, a.check_in_at
            FROM dorm_bed bd
            LEFT JOIN dorm_assignment a ON a.bed_id = bd.id AND a.deleted = 0 AND a.status = 1
            LEFT JOIN student s ON s.id = a.student_id AND s.deleted = 0
            LEFT JOIN clazz c ON c.id = s.clazz_id AND c.deleted = 0
            WHERE bd.deleted = 0 AND bd.room_id = #{roomId}
              <if test="onlyFree"> AND bd.status = 0</if>
            ORDER BY LENGTH(bd.bed_no), bd.bed_no, bd.id
            </script>
            """)
    List<Map<String, Object>> listByRoom(@Param("roomId") Long roomId, @Param("onlyFree") boolean onlyFree);

    /** 房间已占用床位数（容量校验的唯一口径）。 */
    @Select("SELECT COUNT(*) FROM dorm_bed WHERE room_id = #{roomId} AND deleted = 0 AND status = 1")
    long countOccupiedByRoom(@Param("roomId") Long roomId);

    /** 房间未删除床位数（新增床位不得超过容量）。 */
    @Select("SELECT COUNT(*) FROM dorm_bed WHERE room_id = #{roomId} AND deleted = 0")
    long countByRoom(@Param("roomId") Long roomId);

    @Update("UPDATE dorm_bed SET status = #{status}, updated_at = CURRENT_TIMESTAMP "
            + "WHERE id = #{id} AND deleted = 0")
    int updateStatus(@Param("id") Long id, @Param("status") int status);

    /** 条件更新（CAS）：状态与预期不符时返回 0 行，调用方回滚并报 409。 */
    @Update("UPDATE dorm_bed SET status = #{status}, updated_at = CURRENT_TIMESTAMP "
            + "WHERE id = #{id} AND deleted = 0 AND status = #{expect}")
    int updateStatusIf(@Param("id") Long id, @Param("status") int status, @Param("expect") int expect);
}
