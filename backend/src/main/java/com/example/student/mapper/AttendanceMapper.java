package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.Attendance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface AttendanceMapper extends BaseMapper<Attendance> {

    /**
     * 出勤汇总（D-1 口径的唯一来源）：应到 = 出勤+迟到+请假+缺勤；出勤率由 ScoreCalc 计算。
     */
    @Select("""
            <script>
            SELECT COUNT(*)                                    AS total,
                   COALESCE(SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END), 0) AS attend,
                   COALESCE(SUM(CASE WHEN status = 2 THEN 1 ELSE 0 END), 0) AS late_count,
                   COALESCE(SUM(CASE WHEN status = 3 THEN 1 ELSE 0 END), 0) AS leave_count,
                   COALESCE(SUM(CASE WHEN status = 4 THEN 1 ELSE 0 END), 0) AS absent
            FROM attendance
            WHERE deleted = 0
              <if test="studentId != null"> AND student_id = #{studentId} </if>
              <if test="clazzId != null"> AND student_id IN (SELECT id FROM student WHERE deleted = 0 AND clazz_id = #{clazzId}) </if>
              <if test="courseId != null"> AND course_id = #{courseId} </if>
              <if test="courseIds != null"> AND course_id IN
                  <foreach collection="courseIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
              <if test="start != null"> AND attendance_date &gt;= #{start} </if>
              <if test="end != null"> AND attendance_date &lt;= #{end} </if>
            </script>
            """)
    Map<String, Object> summary(@Param("studentId") Long studentId,
                                @Param("clazzId") Long clazzId,
                                @Param("courseId") Long courseId,
                                @Param("courseIds") List<Long> courseIds,
                                @Param("start") LocalDate start,
                                @Param("end") LocalDate end);

    /**
     * 按日期分组的出勤趋势（出勤 + 迟到 计为出勤）。
     */
    @Select("""
            <script>
            SELECT attendance_date AS name,
                   COUNT(*)                                               AS total,
                   COALESCE(SUM(CASE WHEN status IN (1, 2) THEN 1 ELSE 0 END), 0) AS attend
            FROM attendance
            WHERE deleted = 0
              <if test="studentId != null"> AND student_id = #{studentId} </if>
              <if test="courseId != null"> AND course_id = #{courseId} </if>
              <if test="courseIds != null"> AND course_id IN
                  <foreach collection="courseIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
              <if test="start != null"> AND attendance_date &gt;= #{start} </if>
              <if test="end != null"> AND attendance_date &lt;= #{end} </if>
            GROUP BY attendance_date
            ORDER BY attendance_date
            </script>
            """)
    List<Map<String, Object>> trend(@Param("studentId") Long studentId,
                                    @Param("courseId") Long courseId,
                                    @Param("courseIds") List<Long> courseIds,
                                    @Param("start") LocalDate start,
                                    @Param("end") LocalDate end);

    /**
     * 今日出勤汇总（看板 D-5）。
     */
    @Select("""
            <script>
            SELECT COUNT(*)                                    AS total,
                   COALESCE(SUM(CASE WHEN status IN (1, 2) THEN 1 ELSE 0 END), 0) AS attend
            FROM attendance
            WHERE deleted = 0 AND attendance_date = #{date}
              <if test="courseIds != null"> AND course_id IN
                  <foreach collection="courseIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
              </if>
            </script>
            """)
    Map<String, Object> todaySummary(@Param("date") LocalDate date,
                                     @Param("courseIds") List<Long> courseIds);
}
