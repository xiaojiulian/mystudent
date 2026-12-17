package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.entity.DormRoom;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface DormRoomMapper extends BaseMapper<DormRoom> {

    @Select("SELECT * FROM dorm_room WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    DormRoom lockById(@Param("id") Long id);

    /** 楼栋下已有房间的最大楼层（楼栋层数不得小于它）。 */
    @Select("SELECT MAX(floor) FROM dorm_room WHERE building_id = #{buildingId} AND deleted = 0")
    Integer maxFloorByBuilding(@Param("buildingId") Long buildingId);

    /** 房间分页读模型（含楼栋编号/名称与床位数、已住数）。 */
    @Select("""
            <script>
            SELECT r.id, r.building_id, b.building_no, b.name AS building_name,
                   r.room_no, r.floor, r.capacity, r.gender, r.status, r.remark, r.created_at,
                   (SELECT COUNT(*) FROM dorm_bed bd WHERE bd.room_id = r.id AND bd.deleted = 0) AS bed_count,
                   (SELECT COUNT(*) FROM dorm_bed bd WHERE bd.room_id = r.id AND bd.deleted = 0 AND bd.status = 1) AS occupied_count
            FROM dorm_room r
            JOIN dorm_building b ON b.id = r.building_id AND b.deleted = 0
            WHERE r.deleted = 0
              <if test="buildingId != null"> AND r.building_id = #{buildingId}</if>
              <if test="floor != null"> AND r.floor = #{floor}</if>
              <if test="status != null"> AND r.status = #{status}</if>
              <if test="keyword != null and keyword != ''"> AND r.room_no LIKE CONCAT('%', #{keyword}, '%')</if>
            ORDER BY b.building_no, r.room_no, r.id
            </script>
            """)
    IPage<Map<String, Object>> pageRooms(Page<Map<String, Object>> page,
                                         @Param("buildingId") Long buildingId,
                                         @Param("floor") Integer floor,
                                         @Param("status") Integer status,
                                         @Param("keyword") String keyword);

    /**
     * 房间下拉：仅启用房间；onlyAvailable=true 时仅保留存在空闲床位（status=0）的房间。
     * 不按 occupiedCount &lt; capacity 判定，避免「房未满但无空床」导致级联走死（R-06）。
     */
    @Select("""
            <script>
            SELECT r.id, CONCAT(r.room_no, '（', r.floor, '楼）') AS label, r.capacity,
                   (SELECT COUNT(*) FROM dorm_bed bd WHERE bd.room_id = r.id AND bd.deleted = 0) AS bed_count,
                   (SELECT COUNT(*) FROM dorm_bed bd WHERE bd.room_id = r.id AND bd.deleted = 0 AND bd.status = 0) AS free_count
            FROM dorm_room r
            WHERE r.deleted = 0 AND r.status = 1 AND r.building_id = #{buildingId}
              <if test="onlyAvailable">
                AND EXISTS (SELECT 1 FROM dorm_bed bd2
                            WHERE bd2.room_id = r.id AND bd2.deleted = 0 AND bd2.status = 0)
              </if>
            ORDER BY r.floor, r.room_no, r.id
            </script>
            """)
    List<Map<String, Object>> options(@Param("buildingId") Long buildingId,
                                      @Param("onlyAvailable") boolean onlyAvailable);
}
