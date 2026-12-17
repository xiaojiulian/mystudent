package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.entity.DormTransferRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface DormTransferRequestMapper extends BaseMapper<DormTransferRequest> {

    @Select("SELECT * FROM dorm_transfer_request WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    DormTransferRequest lockById(@Param("id") Long id);

    /** 锁定该学生全部待审批申请（按 id 升序，与审批同锁序，D-20）。 */
    @Select("SELECT * FROM dorm_transfer_request WHERE student_id = #{studentId} "
            + "AND status = 0 AND deleted = 0 ORDER BY id FOR UPDATE")
    List<DormTransferRequest> lockPendingByStudent(@Param("studentId") Long studentId);

    @Select("SELECT COUNT(*) FROM dorm_transfer_request WHERE student_id = #{studentId} "
            + "AND status = 0 AND deleted = 0")
    long countPendingByStudent(@Param("studentId") Long studentId);

    /** 调宿分页读模型：待审批优先，再按申请时间倒序；维度表不过滤 deleted（历史可追溯）。 */
    @Select("""
            <script>
            SELECT t.id, t.student_id, s.student_no, s.name AS student_name, c.class_name AS clazz_name,
                   t.from_bed_id, fb.bed_no AS from_bed_no, fr.room_no AS from_room_no,
                   fbd.building_no AS from_building_no,
                   t.to_bed_id, tb.bed_no AS to_bed_no, tr.room_no AS to_room_no,
                   tbd.building_no AS to_building_no,
                   t.reason, t.status, t.applicant_id, t.applicant_name, t.created_at,
                   t.approver_id, t.approver_name, t.approve_remark, t.approved_at
            FROM dorm_transfer_request t
            JOIN student s ON s.id = t.student_id
            LEFT JOIN clazz c ON c.id = s.clazz_id
            LEFT JOIN dorm_bed fb ON fb.id = t.from_bed_id
            LEFT JOIN dorm_room fr ON fr.id = fb.room_id
            LEFT JOIN dorm_building fbd ON fbd.id = fr.building_id
            LEFT JOIN dorm_bed tb ON tb.id = t.to_bed_id
            LEFT JOIN dorm_room tr ON tr.id = tb.room_id
            LEFT JOIN dorm_building tbd ON tbd.id = tr.building_id
            WHERE t.deleted = 0
              <if test="status != null"> AND t.status = #{status}</if>
              <if test="studentId != null"> AND t.student_id = #{studentId}</if>
              <if test="studentKeyword != null and studentKeyword != ''">
                AND (s.student_no LIKE CONCAT('%', #{studentKeyword}, '%')
                     OR s.name LIKE CONCAT('%', #{studentKeyword}, '%'))
              </if>
            ORDER BY t.status ASC, t.created_at DESC, t.id DESC
            </script>
            """)
    IPage<Map<String, Object>> pageTransfers(Page<Map<String, Object>> page,
                                             @Param("status") Integer status,
                                             @Param("studentKeyword") String studentKeyword,
                                             @Param("studentId") Long studentId);

    @Select("""
            SELECT t.id, t.student_id, s.student_no, s.name AS student_name, c.class_name AS clazz_name,
                   t.from_bed_id, fb.bed_no AS from_bed_no, fr.room_no AS from_room_no,
                   fbd.building_no AS from_building_no,
                   t.to_bed_id, tb.bed_no AS to_bed_no, tr.room_no AS to_room_no,
                   tbd.building_no AS to_building_no,
                   t.reason, t.status, t.applicant_id, t.applicant_name, t.created_at,
                   t.approver_id, t.approver_name, t.approve_remark, t.approved_at
            FROM dorm_transfer_request t
            JOIN student s ON s.id = t.student_id
            LEFT JOIN clazz c ON c.id = s.clazz_id
            LEFT JOIN dorm_bed fb ON fb.id = t.from_bed_id
            LEFT JOIN dorm_room fr ON fr.id = fb.room_id
            LEFT JOIN dorm_building fbd ON fbd.id = fr.building_id
            LEFT JOIN dorm_bed tb ON tb.id = t.to_bed_id
            LEFT JOIN dorm_room tr ON tr.id = tb.room_id
            LEFT JOIN dorm_building tbd ON tbd.id = tr.building_id
            WHERE t.deleted = 0 AND t.student_id = #{studentId}
            ORDER BY t.created_at DESC, t.id DESC
            """)
    List<Map<String, Object>> listByStudent(@Param("studentId") Long studentId);
}
