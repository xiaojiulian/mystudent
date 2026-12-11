package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.dto.LeaveDTO;
import com.example.student.entity.Clazz;
import com.example.student.entity.Course;
import com.example.student.entity.Enrollment;
import com.example.student.entity.LeaveRequest;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.LeaveRequestMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.service.AttendanceService;
import com.example.student.service.LeaveService;
import com.example.student.util.DictUtil;
import com.example.student.vo.LeaveVO;
import com.example.student.vo.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LeaveServiceImpl implements LeaveService {

    private static final int STATUS_PENDING = 0;
    private static final int STATUS_APPROVED = 1;
    private static final int STATUS_REJECTED = 2;
    private static final int STATUS_CANCELLED = 3;

    private final LeaveRequestMapper leaveRequestMapper;
    private final StudentMapper studentMapper;
    private final ClazzMapper clazzMapper;
    private final CourseMapper courseMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final AttendanceService attendanceService;
    private final DataScope dataScope;

    public LeaveServiceImpl(LeaveRequestMapper leaveRequestMapper,
                            StudentMapper studentMapper,
                            ClazzMapper clazzMapper,
                            CourseMapper courseMapper,
                            EnrollmentMapper enrollmentMapper,
                            AttendanceService attendanceService,
                            DataScope dataScope) {
        this.leaveRequestMapper = leaveRequestMapper;
        this.studentMapper = studentMapper;
        this.clazzMapper = clazzMapper;
        this.courseMapper = courseMapper;
        this.enrollmentMapper = enrollmentMapper;
        this.attendanceService = attendanceService;
        this.dataScope = dataScope;
    }

    @Override
    @Transactional
    public LeaveVO submit(LeaveDTO dto) {
        Long studentId = dataScope.currentStudentId();
        if (dto.endTime().isBefore(dto.startTime())) {
            throw new BusinessException(400, "结束时间不能早于开始时间");
        }
        if (dto.courseId() != null && courseMapper.selectById(dto.courseId()) == null) {
            throw new BusinessException("所选课程不存在");
        }
        LeaveRequest leave = new LeaveRequest();
        leave.setStudentId(studentId);
        leave.setCourseId(dto.courseId());
        leave.setStartTime(dto.startTime());
        leave.setEndTime(dto.endTime());
        leave.setReason(dto.reason());
        leave.setStatus(STATUS_PENDING);
        leaveRequestMapper.insert(leave);
        return toVOList(List.of(leave)).get(0);
    }

    @Override
    public List<LeaveVO> mine() {
        Long studentId = dataScope.currentStudentId();
        return toVOList(leaveRequestMapper.selectList(Wrappers.<LeaveRequest>lambdaQuery()
                .eq(LeaveRequest::getStudentId, studentId)
                .orderByDesc(LeaveRequest::getId)));
    }

    @Override
    public PageResult<LeaveVO> pageQuery(long page, long size, Integer status, Long studentId, Long clazzId) {
        Set<Long> studentScope = null;
        if (UserContext.isTeacher()) {
            studentScope = teacherStudentScope();
            if (studentScope.isEmpty()) {
                return new PageResult<>(List.of(), 0, page, size);
            }
        } else if (!UserContext.isAdmin()) {
            throw new BusinessException(403, "无权访问请假审批列表");
        }
        Set<Long> clazzStudents = clazzId == null ? null : studentIdsInClazz(clazzId);
        if (clazzStudents != null && clazzStudents.isEmpty()) {
            return new PageResult<>(List.of(), 0, page, size);
        }
        Page<LeaveRequest> result = leaveRequestMapper.selectPage(new Page<>(page, size),
                Wrappers.<LeaveRequest>lambdaQuery()
                .eq(status != null, LeaveRequest::getStatus, status)
                .eq(studentId != null, LeaveRequest::getStudentId, studentId)
                .in(studentScope != null, LeaveRequest::getStudentId, studentScope)
                .in(clazzStudents != null, LeaveRequest::getStudentId, clazzStudents)
                .orderByAsc(LeaveRequest::getStatus)
                .orderByDesc(LeaveRequest::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional
    public void approve(Long id, String remark) {
        LeaveRequest leave = requirePending(id);
        ensureCanApprove(leave);
        leave.setStatus(STATUS_APPROVED);
        fillApprover(leave, remark);
        leaveRequestMapper.updateById(leave);
        attendanceService.applyLeave(leave);
    }

    @Override
    @Transactional
    public void reject(Long id, String remark) {
        LeaveRequest leave = requirePending(id);
        ensureCanApprove(leave);
        leave.setStatus(STATUS_REJECTED);
        fillApprover(leave, remark);
        leaveRequestMapper.updateById(leave);
        attendanceService.revertLeave(leave);
    }

    @Override
    @Transactional
    public void cancel(Long id) {
        Long studentId = dataScope.currentStudentId();
        LeaveRequest leave = leaveRequestMapper.selectById(id);
        if (leave == null) {
            throw new BusinessException(404, "请假申请不存在");
        }
        if (!studentId.equals(leave.getStudentId())) {
            throw new BusinessException(403, "仅能撤销本人的请假申请");
        }
        if (leave.getStatus() == null || leave.getStatus() != STATUS_PENDING) {
            throw new BusinessException(409, "仅待审批的申请可撤销");
        }
        leave.setStatus(STATUS_CANCELLED);
        leaveRequestMapper.updateById(leave);
    }

    private LeaveRequest requirePending(Long id) {
        LeaveRequest leave = leaveRequestMapper.selectById(id);
        if (leave == null) {
            throw new BusinessException(404, "请假申请不存在");
        }
        if (leave.getStatus() == null || leave.getStatus() != STATUS_PENDING) {
            throw new BusinessException(409, "该申请已处理，不能重复审批");
        }
        return leave;
    }

    private void ensureCanApprove(LeaveRequest leave) {
        if (UserContext.isAdmin()) {
            return;
        }
        if (!UserContext.isTeacher()) {
            throw new BusinessException(403, "无权审批请假");
        }
        Long teacherId = dataScope.currentTeacherId();
        boolean headTeacher = isHeadTeacherOfStudent(teacherId, leave.getStudentId());
        boolean courseOwner = leave.getCourseId() != null && ownsCourse(teacherId, leave.getCourseId());
        boolean studentInOwnCourse = leave.getCourseId() == null
                && studentTakesOwnCourse(teacherId, leave.getStudentId());
        if (!headTeacher && !courseOwner && !studentInOwnCourse) {
            throw new BusinessException(403, "仅能审批本人所辖班级或所授课程的请假");
        }
    }

    private void fillApprover(LeaveRequest leave, String remark) {
        leave.setApproverId(UserContext.getUserId());
        leave.setApproverName(UserContext.get() == null ? null : UserContext.get().realName());
        leave.setApproveRemark(remark);
        leave.setApprovedAt(LocalDateTime.now());
    }

    private boolean isHeadTeacherOfStudent(Long teacherId, Long studentId) {
        Student student = studentMapper.selectById(studentId);
        if (student == null || student.getClazzId() == null) {
            return false;
        }
        Clazz clazz = clazzMapper.selectById(student.getClazzId());
        return clazz != null && teacherId.equals(clazz.getHeadTeacherId());
    }

    private boolean ownsCourse(Long teacherId, Long courseId) {
        Course course = courseMapper.selectById(courseId);
        return course != null && teacherId.equals(course.getTeacherId());
    }

    private boolean studentTakesOwnCourse(Long teacherId, Long studentId) {
        Set<Long> ownCourseIds = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                        .eq(Course::getTeacherId, teacherId)
                        .select(Course::getId))
                .stream().map(Course::getId).collect(Collectors.toSet());
        if (ownCourseIds.isEmpty()) {
            return false;
        }
        return enrollmentMapper.selectCount(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getStudentId, studentId)
                .eq(Enrollment::getStatus, 1)
                .in(Enrollment::getCourseId, ownCourseIds)) > 0;
    }

    private Set<Long> teacherStudentScope() {
        Long teacherId = dataScope.currentTeacherId();
        Set<Long> clazzIds = dataScope.teacherClazzIds(teacherId);
        Set<Long> studentIds = new HashSet<>();
        if (!clazzIds.isEmpty()) {
            studentIds.addAll(studentIdsInClazzes(clazzIds));
        }
        Set<Long> courseIds = dataScope.teacherCourseIds(teacherId);
        if (!courseIds.isEmpty()) {
            studentIds.addAll(studentIdsInCourses(courseIds));
        }
        return studentIds;
    }

    private Set<Long> studentIdsInClazz(Long clazzId) {
        return studentMapper.selectList(Wrappers.<Student>lambdaQuery()
                        .eq(Student::getClazzId, clazzId).select(Student::getId))
                .stream().map(Student::getId).collect(Collectors.toSet());
    }

    private Set<Long> studentIdsInClazzes(Set<Long> clazzIds) {
        return studentMapper.selectList(Wrappers.<Student>lambdaQuery()
                        .in(Student::getClazzId, clazzIds).select(Student::getId))
                .stream().map(Student::getId).collect(Collectors.toSet());
    }

    private Set<Long> studentIdsInCourses(Set<Long> courseIds) {
        return enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                        .in(Enrollment::getCourseId, courseIds)
                        .eq(Enrollment::getStatus, 1)
                        .select(Enrollment::getStudentId))
                .stream().map(Enrollment::getStudentId)
                .collect(Collectors.toSet());
    }

    private List<LeaveVO> toVOList(List<LeaveRequest> leaves) {
        if (leaves.isEmpty()) {
            return List.of();
        }
        Set<Long> studentIds = leaves.stream().map(LeaveRequest::getStudentId).collect(Collectors.toSet());
        Map<Long, Student> students = studentMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity(), (a, b) -> a));
        Set<Long> clazzIds = students.values().stream().map(Student::getClazzId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> clazzNames = clazzIds.isEmpty() ? Map.of()
                : clazzMapper.selectBatchIds(clazzIds).stream()
                .collect(Collectors.toMap(Clazz::getId, Clazz::getClassName, (a, b) -> a));
        Set<Long> courseIds = leaves.stream().map(LeaveRequest::getCourseId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> courseNames = courseIds.isEmpty() ? Map.of()
                : courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Course::getCourseName, (a, b) -> a));
        return leaves.stream().map(leave -> {
            Student student = students.get(leave.getStudentId());
            return new LeaveVO(
                    leave.getId(),
                    leave.getStudentId(),
                    student == null ? null : student.getStudentNo(),
                    student == null ? null : student.getName(),
                    student == null || student.getClazzId() == null ? null : clazzNames.get(student.getClazzId()),
                    leave.getCourseId(),
                    leave.getCourseId() == null ? null : courseNames.get(leave.getCourseId()),
                    leave.getStartTime(),
                    leave.getEndTime(),
                    leave.getReason(),
                    leave.getStatus(),
                    DictUtil.leaveStatus(leave.getStatus()),
                    leave.getApproverName(),
                    leave.getApproveRemark(),
                    leave.getApprovedAt(),
                    leave.getCreatedAt());
        }).toList();
    }
}
