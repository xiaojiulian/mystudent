package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.dto.AttendanceTakeDTO;
import com.example.student.entity.Attendance;
import com.example.student.entity.Course;
import com.example.student.entity.LeaveRequest;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.AttendanceMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.LeaveRequestMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.service.AttendanceService;
import com.example.student.util.DictUtil;
import com.example.student.util.ScoreCalc;
import com.example.student.vo.AttendanceStatsVO;
import com.example.student.vo.AttendanceVO;
import com.example.student.vo.ChartItemVO;
import com.example.student.vo.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private static final int STATUS_ATTEND = 1;
    private static final int STATUS_LATE = 2;
    private static final int STATUS_LEAVE = 3;
    private static final int STATUS_ABSENT = 4;

    /** 由请假审批写入的考勤备注标记：用于精确回滚，避免误改其他请假记录（F-4）。 */
    static final String LEAVE_REMARK = "请假审批通过";
    static final String LEAVE_ROLLBACK_REMARK = "请假未通过";

    private final AttendanceMapper attendanceMapper;
    private final CourseMapper courseMapper;
    private final StudentMapper studentMapper;
    private final LeaveRequestMapper leaveRequestMapper;
    private final DataScope dataScope;

    public AttendanceServiceImpl(AttendanceMapper attendanceMapper,
                                 CourseMapper courseMapper,
                                 StudentMapper studentMapper,
                                 LeaveRequestMapper leaveRequestMapper,
                                 DataScope dataScope) {
        this.attendanceMapper = attendanceMapper;
        this.courseMapper = courseMapper;
        this.studentMapper = studentMapper;
        this.leaveRequestMapper = leaveRequestMapper;
        this.dataScope = dataScope;
    }

    @Override
    @Transactional
    public int take(AttendanceTakeDTO dto) {
        ensureTeacherOwns(dto.courseId());
        int affected = 0;
        for (AttendanceTakeDTO.Item item : dto.records()) {
            if (studentMapper.selectById(item.studentId()) == null) {
                throw new BusinessException("学生不存在：" + item.studentId());
            }
            int status = item.status();
            Long sourceLeaveId = null;
            // BR-5：已审批通过的请假如被记为缺勤，按「请假」计，并记录来源申请（供 F-4 精确回滚）
            if (status == STATUS_ABSENT) {
                sourceLeaveId = approvedLeaveId(item.studentId(), dto.courseId(), dto.attendanceDate());
                if (sourceLeaveId != null) {
                    status = STATUS_LEAVE;
                }
            }
            Attendance existing = attendanceMapper.selectOne(Wrappers.<Attendance>lambdaQuery()
                    .eq(Attendance::getStudentId, item.studentId())
                    .eq(Attendance::getCourseId, dto.courseId())
                    .eq(Attendance::getAttendanceDate, dto.attendanceDate()));
            if (existing == null) {
                Attendance attendance = new Attendance();
                attendance.setStudentId(item.studentId());
                attendance.setCourseId(dto.courseId());
                attendance.setAttendanceDate(dto.attendanceDate());
                attendance.setStatus(status);
                attendance.setRecorderId(UserContext.getUserId());
                attendance.setRemark(item.remark());
                attendance.setLeaveId(sourceLeaveId);
                attendanceMapper.insert(attendance);
            } else {
                existing.setStatus(status);
                existing.setRecorderId(UserContext.getUserId());
                existing.setRemark(item.remark());
                // 教师显式点名覆盖后，不再归属原请假申请
                existing.setLeaveId(sourceLeaveId);
                attendanceMapper.updateById(existing);
            }
            affected++;
        }
        return affected;
    }

    @Override
    public PageResult<AttendanceVO> pageQuery(long page, long size, Long courseId, Long studentId,
                                              Long clazzId, Integer status, LocalDate start, LocalDate end) {
        Long scopedStudent = studentId;
        Set<Long> courseScope = null;
        if (UserContext.isStudent()) {
            scopedStudent = dataScope.currentStudentId();
        } else if (UserContext.isTeacher()) {
            courseScope = dataScope.teacherCourseIds(dataScope.currentTeacherId());
            if (courseScope.isEmpty()) {
                return new PageResult<>(List.of(), 0, page, size);
            }
        }
        Set<Long> studentIds = clazzId == null ? null : studentIdsInClazz(clazzId);
        if (studentIds != null && studentIds.isEmpty()) {
            return new PageResult<>(List.of(), 0, page, size);
        }
        Page<Attendance> result = attendanceMapper.selectPage(new Page<>(page, size),
                Wrappers.<Attendance>lambdaQuery()
                .eq(scopedStudent != null, Attendance::getStudentId, scopedStudent)
                .in(studentIds != null, Attendance::getStudentId, studentIds)
                .in(courseScope != null, Attendance::getCourseId, courseScope)
                .eq(courseId != null, Attendance::getCourseId, courseId)
                .eq(status != null, Attendance::getStatus, status)
                .ge(start != null, Attendance::getAttendanceDate, start)
                .le(end != null, Attendance::getAttendanceDate, end)
                .orderByDesc(Attendance::getAttendanceDate)
                .orderByDesc(Attendance::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    @Override
    public AttendanceStatsVO stats(Long studentId, Long courseId, Long clazzId,
                                   LocalDate start, LocalDate end) {
        Long scopedStudent = studentId;
        List<Long> courseIds = null;
        if (UserContext.isStudent()) {
            scopedStudent = dataScope.currentStudentId();
        } else if (UserContext.isTeacher()) {
            Set<Long> scope = dataScope.teacherCourseIds(dataScope.currentTeacherId());
            courseIds = List.copyOf(scope);
            if (courseIds.isEmpty()) {
                return emptyStats();
            }
        }
        Map<String, Object> row = attendanceMapper.summary(scopedStudent, clazzId, courseId, courseIds,
                start, end);
        long attend = longOf(row, "attend");
        long late = longOf(row, "late_count");
        long leave = longOf(row, "leave_count");
        long absent = longOf(row, "absent");
        long total = longOf(row, "total");
        BigDecimal rate = ScoreCalc.attendanceRate(attend, late, leave, absent);
        List<ChartItemVO> trend = new ArrayList<>();
        for (Map<String, Object> item : attendanceMapper.trend(scopedStudent, courseId, courseIds, start, end)) {
            Object name = item.get("name");
            Object value = item.get("attend");
            if (name != null && value instanceof Number number) {
                trend.add(ChartItemVO.of(String.valueOf(name), number));
            }
        }
        return new AttendanceStatsVO(attend, late, leave, absent, total, rate, trend);
    }

    @Override
    @Transactional
    public void applyLeave(LeaveRequest leave) {
        for (Attendance attendance : attendanceInRange(leave)) {
            // F-4 / BR-5：只把「缺勤」改写为「请假」；已确认的「出勤 / 迟到」保持不变（不回撤现场事实）
            if (attendance.getStatus() != null && attendance.getStatus() == STATUS_ABSENT) {
                attendance.setStatus(STATUS_LEAVE);
                attendance.setRemark(LEAVE_REMARK);
                attendance.setLeaveId(leave.getId());
                attendanceMapper.updateById(attendance);
            }
        }
    }

    @Override
    @Transactional
    public void revertLeave(LeaveRequest leave) {
        for (Attendance attendance : attendanceInRange(leave)) {
            // F-4：仅回滚由「本申请」审批写入的考勤（leave_id 精确匹配），不误改其他申请或其他状态。
            // 注：当前状态机下驳回仅作用于「待审批」申请，而待审批申请不会写入考勤，
            // 因此该分支实际为防御性；保留是为了让 revert 语义可精确归属，避免整段回退造成数据破坏。
            if (attendance.getStatus() != null && attendance.getStatus() == STATUS_LEAVE
                    && leave.getId() != null && leave.getId().equals(attendance.getLeaveId())) {
                // 显式 set 置空：updateById 默认忽略 null 字段，无法清空 leave_id
                attendanceMapper.update(null, Wrappers.<Attendance>lambdaUpdate()
                        .eq(Attendance::getId, attendance.getId())
                        .set(Attendance::getStatus, STATUS_ABSENT)
                        .set(Attendance::getRemark, LEAVE_ROLLBACK_REMARK)
                        .set(Attendance::getLeaveId, null));
            }
        }
    }

    private List<Attendance> attendanceInRange(LeaveRequest leave) {
        LocalDate start = leave.getStartTime().toLocalDate();
        LocalDate end = leave.getEndTime().toLocalDate();
        return attendanceMapper.selectList(Wrappers.<Attendance>lambdaQuery()
                .eq(Attendance::getStudentId, leave.getStudentId())
                .eq(leave.getCourseId() != null, Attendance::getCourseId, leave.getCourseId())
                .ge(Attendance::getAttendanceDate, start)
                .le(Attendance::getAttendanceDate, end));
    }

    /** 命中「已审批通过且覆盖该日期与课程」的请假申请 id；无则 null。 */
    private Long approvedLeaveId(Long studentId, Long courseId, LocalDate date) {
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(23, 59, 59);
        List<LeaveRequest> leaves = leaveRequestMapper.selectList(Wrappers.<LeaveRequest>lambdaQuery()
                .eq(LeaveRequest::getStudentId, studentId)
                .eq(LeaveRequest::getStatus, 1)
                .and(wrapper -> wrapper.isNull(LeaveRequest::getCourseId)
                        .or().eq(LeaveRequest::getCourseId, courseId))
                .le(LeaveRequest::getStartTime, endOfDay)
                .ge(LeaveRequest::getEndTime, startOfDay)
                .orderByDesc(LeaveRequest::getId)
                .last("LIMIT 1"));
        return leaves.isEmpty() ? null : leaves.get(0).getId();
    }

    private AttendanceStatsVO emptyStats() {
        return new AttendanceStatsVO(0, 0, 0, 0, 0, null, List.of());
    }

    private void ensureTeacherOwns(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        if (UserContext.isTeacher()) {
            Long teacherId = dataScope.currentTeacherId();
            if (!teacherId.equals(course.getTeacherId())) {
                throw new BusinessException(403, "仅能对本人所授课程点名");
            }
        } else if (!UserContext.isAdmin()) {
            throw new BusinessException(403, "无权点名");
        }
    }

    private Set<Long> studentIdsInClazz(Long clazzId) {
        return studentMapper.selectList(Wrappers.<Student>lambdaQuery()
                        .eq(Student::getClazzId, clazzId)
                        .select(Student::getId))
                .stream().map(Student::getId).collect(Collectors.toSet());
    }

    private List<AttendanceVO> toVOList(List<Attendance> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        Set<Long> studentIds = records.stream().map(Attendance::getStudentId).collect(Collectors.toSet());
        Set<Long> courseIds = records.stream().map(Attendance::getCourseId).collect(Collectors.toSet());
        Map<Long, Student> students = studentMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity(), (a, b) -> a));
        Map<Long, Course> courses = courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity(), (a, b) -> a));
        return records.stream().map(record -> {
            Student student = students.get(record.getStudentId());
            Course course = courses.get(record.getCourseId());
            return new AttendanceVO(
                    record.getId(),
                    record.getStudentId(),
                    student == null ? null : student.getStudentNo(),
                    student == null ? null : student.getName(),
                    record.getCourseId(),
                    course == null ? null : course.getCourseName(),
                    record.getAttendanceDate(),
                    record.getStatus(),
                    DictUtil.attendanceStatus(record.getStatus()),
                    record.getRemark(),
                    record.getCreatedAt());
        }).toList();
    }

    private static long longOf(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
