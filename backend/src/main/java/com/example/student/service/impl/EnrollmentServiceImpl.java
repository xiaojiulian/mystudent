package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.entity.Clazz;
import com.example.student.entity.Course;
import com.example.student.entity.CourseSchedule;
import com.example.student.entity.Enrollment;
import com.example.student.entity.Student;
import com.example.student.entity.Teacher;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.CourseScheduleMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.service.EnrollmentService;
import com.example.student.util.DictUtil;
import com.example.student.vo.EnrollmentVO;
import com.example.student.vo.EnrollableCourseVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 选课域：容量 / 窗口 / 冲突 / 重复 / 年级校验（BR-8 / AC-B5），并发以行锁 + 生效唯一索引兜底。
 */
@Service
public class EnrollmentServiceImpl implements EnrollmentService {

    private final EnrollmentMapper enrollmentMapper;
    private final CourseMapper courseMapper;
    private final CourseScheduleMapper courseScheduleMapper;
    private final StudentMapper studentMapper;
    private final ClazzMapper clazzMapper;
    private final TeacherMapper teacherMapper;
    private final DataScope dataScope;

    public EnrollmentServiceImpl(EnrollmentMapper enrollmentMapper,
                                 CourseMapper courseMapper,
                                 CourseScheduleMapper courseScheduleMapper,
                                 StudentMapper studentMapper,
                                 ClazzMapper clazzMapper,
                                 TeacherMapper teacherMapper,
                                 DataScope dataScope) {
        this.enrollmentMapper = enrollmentMapper;
        this.courseMapper = courseMapper;
        this.courseScheduleMapper = courseScheduleMapper;
        this.studentMapper = studentMapper;
        this.clazzMapper = clazzMapper;
        this.teacherMapper = teacherMapper;
        this.dataScope = dataScope;
    }

    @Override
    public List<EnrollableCourseVO> available() {
        Long studentId = dataScope.currentStudentId();
        Student student = studentMapper.selectById(studentId);
        Integer grade = gradeOf(student);
        Set<Long> enrolled = activeCourseIds(studentId);
        // 本人选课记录 id（courseId → enrollmentId）：供前端「选课中心」退课定位记录（PG-10）。
        Map<Long, Long> activeEnrollmentIds = activeEnrollmentIds(studentId);
        List<Course> courses = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .orderByAsc(Course::getCourseNo));
        Map<Long, List<CourseSchedule>> schedules = loadSchedules(courses);
        Map<Long, Integer> enrolledCounts = new HashMap<>();
        List<EnrollableCourseVO> items = new ArrayList<>();
        for (Course course : courses) {
            int selected = enrolledCounts.computeIfAbsent(course.getId(),
                    id -> (int) enrollmentMapper.countActiveByCourse(id));
            String reason = reasonNotEnrollable(course, grade, enrolled, selected, schedules);
            items.add(toVO(course, activeEnrollmentIds.get(course.getId()), selected, reason == null, reason));
        }
        return items;
    }

    @Override
    @Transactional
    public EnrollmentVO enroll(Long courseId) {
        Long studentId = dataScope.currentStudentId();
        // 行锁：同一课程并发选课串行化，保证已选数 ≤ 容量（BD-4）
        if (courseMapper.lockById(courseId) == null) {
            throw new BusinessException(404, "课程不存在");
        }
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        Student student = studentMapper.selectById(studentId);
        Integer grade = gradeOf(student);
        Set<Long> enrolled = activeCourseIds(studentId);

        ensureWindow(course);
        ensureNotDuplicated(enrolled, courseId);
        ensureCapacity(course);
        ensureTimeConflict(courseId, enrolled);
        ensureGrade(course, grade);

        Enrollment enrollment = new Enrollment();
        enrollment.setStudentId(studentId);
        enrollment.setCourseId(courseId);
        enrollment.setEnrollTime(LocalDateTime.now());
        enrollment.setStatus(1);
        enrollmentMapper.insert(enrollment);
        return toVO(enrollment, student, course);
    }

    @Override
    @Transactional
    public void drop(Long enrollmentId) {
        Long studentId = dataScope.currentStudentId();
        Enrollment enrollment = enrollmentMapper.selectById(enrollmentId);
        if (enrollment == null) {
            throw new BusinessException(404, "选课记录不存在");
        }
        if (!studentId.equals(enrollment.getStudentId())) {
            throw new BusinessException(403, "仅能退选本人已选课程");
        }
        // 逻辑删除：释放生效唯一索引，允许之后重新选课
        enrollmentMapper.deleteById(enrollmentId);
    }

    @Override
    public List<EnrollmentVO> courseEnrollments(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        if (UserContext.isTeacher()) {
            Long teacherId = dataScope.currentTeacherId();
            if (!teacherId.equals(course.getTeacherId())) {
                throw new BusinessException(403, "仅能查看本人所授课程的名单");
            }
        } else if (!UserContext.isAdmin()) {
            throw new BusinessException(403, "无权查看选课名单");
        }
        List<Enrollment> enrollments = enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getCourseId, courseId)
                .eq(Enrollment::getStatus, 1)
                .orderByAsc(Enrollment::getEnrollTime));
        Map<Long, Student> students = loadStudents(enrollments);
        return enrollments.stream()
                .map(enrollment -> toVO(enrollment, students.get(enrollment.getStudentId()), course))
                .toList();
    }

    private Set<Long> activeCourseIds(Long studentId) {
        return enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStudentId, studentId)
                        .eq(Enrollment::getStatus, 1)
                        .select(Enrollment::getCourseId))
                .stream().map(Enrollment::getCourseId).collect(Collectors.toSet());
    }

    /** 本人「已选」记录：courseId → enrollmentId（退课需要记录 id，PG-10）。 */
    private Map<Long, Long> activeEnrollmentIds(Long studentId) {
        return enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStudentId, studentId)
                        .eq(Enrollment::getStatus, 1))
                .stream()
                .collect(Collectors.toMap(Enrollment::getCourseId, Enrollment::getId, (a, b) -> a));
    }

    private Integer gradeOf(Student student) {
        if (student == null || student.getClazzId() == null) {
            return null;
        }
        Clazz clazz = clazzMapper.selectById(student.getClazzId());
        return clazz == null ? null : clazz.getGrade();
    }

    private void ensureWindow(Course course) {
        LocalDateTime now = LocalDateTime.now();
        if (course.getEnrollStart() != null && now.isBefore(course.getEnrollStart())) {
            throw new BusinessException(409, "选课尚未开始");
        }
        if (course.getEnrollEnd() != null && now.isAfter(course.getEnrollEnd())) {
            throw new BusinessException(409, "选课已结束");
        }
    }

    private void ensureNotDuplicated(Set<Long> enrolled, Long courseId) {
        if (enrolled.contains(courseId)) {
            throw new BusinessException(409, "已选过该课程，请勿重复选课");
        }
    }

    private void ensureCapacity(Course course) {
        int capacity = course.getCapacity() == null ? 0 : course.getCapacity();
        if (capacity <= 0) {
            return;
        }
        long selected = enrollmentMapper.countActiveByCourse(course.getId());
        if (selected >= capacity) {
            throw new BusinessException(409, "该课程选课人数已满");
        }
    }

    private void ensureTimeConflict(Long courseId, Set<Long> enrolled) {
        if (enrolled.isEmpty()) {
            return;
        }
        List<CourseSchedule> target = schedulesOf(courseId);
        if (target.isEmpty()) {
            return;
        }
        Map<Long, List<CourseSchedule>> mine = loadSchedulesByIds(enrolled);
        for (CourseSchedule candidate : target) {
            for (Map.Entry<Long, List<CourseSchedule>> entry : mine.entrySet()) {
                for (CourseSchedule existing : entry.getValue()) {
                    if (overlaps(candidate, existing)) {
                        throw new BusinessException(409, "与已选课程上课时间冲突");
                    }
                }
            }
        }
    }

    private boolean overlaps(CourseSchedule a, CourseSchedule b) {
        return a.getWeekday().equals(b.getWeekday())
                && a.getStartSection() <= b.getEndSection()
                && b.getStartSection() <= a.getEndSection();
    }

    private void ensureGrade(Course course, Integer grade) {
        if (!StringUtils.hasText(course.getOpenGrades())) {
            return;
        }
        if (grade == null) {
            throw new BusinessException(409, "未分班学生无法选修限定年级课程");
        }
        for (String part : course.getOpenGrades().split(",")) {
            if (part.trim().equals(String.valueOf(grade))) {
                return;
            }
        }
        throw new BusinessException(409, "该课程未对本年级开放");
    }

    private String reasonNotEnrollable(Course course, Integer grade, Set<Long> enrolled,
                                       int selected, Map<Long, List<CourseSchedule>> schedules) {
        LocalDateTime now = LocalDateTime.now();
        if (course.getEnrollStart() != null && now.isBefore(course.getEnrollStart())) {
            return "选课尚未开始";
        }
        if (course.getEnrollEnd() != null && now.isAfter(course.getEnrollEnd())) {
            return "选课已结束";
        }
        if (enrolled.contains(course.getId())) {
            return "已选";
        }
        int capacity = course.getCapacity() == null ? 0 : course.getCapacity();
        if (capacity > 0 && selected >= capacity) {
            return "人数已满";
        }
        if (StringUtils.hasText(course.getOpenGrades())) {
            if (grade == null) {
                return "未分班";
            }
            boolean allowed = false;
            for (String part : course.getOpenGrades().split(",")) {
                if (part.trim().equals(String.valueOf(grade))) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                return "未对本年级开放";
            }
        }
        List<CourseSchedule> target = schedules.getOrDefault(course.getId(), List.of());
        for (CourseSchedule candidate : target) {
            for (Long otherId : enrolled) {
                for (CourseSchedule existing : schedules.getOrDefault(otherId, List.of())) {
                    if (overlaps(candidate, existing)) {
                        return "与已选课程上课时间冲突";
                    }
                }
            }
        }
        return null;
    }

    private Map<Long, List<CourseSchedule>> loadSchedules(List<Course> courses) {
        Set<Long> ids = courses.stream().map(Course::getId).collect(Collectors.toSet());
        return loadSchedulesByIds(ids);
    }

    private Map<Long, List<CourseSchedule>> loadSchedulesByIds(Set<Long> courseIds) {
        Map<Long, List<CourseSchedule>> result = new HashMap<>();
        if (courseIds == null || courseIds.isEmpty()) {
            return result;
        }
        for (CourseSchedule schedule : courseScheduleMapper.selectList(Wrappers.<CourseSchedule>lambdaQuery()
                .in(CourseSchedule::getCourseId, courseIds))) {
            result.computeIfAbsent(schedule.getCourseId(), key -> new ArrayList<>()).add(schedule);
        }
        return result;
    }

    private List<CourseSchedule> schedulesOf(Long courseId) {
        return courseScheduleMapper.selectList(Wrappers.<CourseSchedule>lambdaQuery()
                .eq(CourseSchedule::getCourseId, courseId));
    }

    private Map<Long, Student> loadStudents(List<Enrollment> enrollments) {
        Set<Long> ids = enrollments.stream().map(Enrollment::getStudentId).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return studentMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Student::getId, student -> student, (a, b) -> a));
    }

    private EnrollmentVO toVO(Enrollment enrollment, Student student, Course course) {
        String clazzName = null;
        if (student != null && student.getClazzId() != null) {
            Clazz clazz = clazzMapper.selectById(student.getClazzId());
            clazzName = clazz == null ? null : clazz.getClassName();
        }
        return new EnrollmentVO(
                enrollment.getId(),
                enrollment.getStudentId(),
                student == null ? null : student.getStudentNo(),
                student == null ? null : student.getName(),
                clazzName,
                enrollment.getCourseId(),
                course == null ? null : course.getCourseNo(),
                course == null ? null : course.getCourseName(),
                enrollment.getEnrollTime(),
                enrollment.getStatus(),
                DictUtil.enrollmentStatus(enrollment.getStatus())
        );
    }

    private EnrollableCourseVO toVO(Course course, Long enrollmentId, int selected, boolean enrollable, String reason) {
        String teacherName = null;
        if (course.getTeacherId() != null) {
            Teacher teacher = teacherMapper.selectById(course.getTeacherId());
            teacherName = teacher == null ? null : teacher.getName();
        }
        return new EnrollableCourseVO(
                course.getId(),
                course.getCourseNo(),
                course.getCourseName(),
                course.getCredit(),
                course.getHours(),
                course.getTeacherId(),
                teacherName,
                course.getSemester(),
                course.getCourseType(),
                DictUtil.courseType(course.getCourseType()),
                course.getCapacity(),
                (long) selected,
                course.getEnrollStart(),
                course.getEnrollEnd(),
                course.getOpenGrades(),
                enrollmentId,
                enrollable,
                reason
        );
    }
}
