package com.example.student.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.entity.Course;
import com.example.student.entity.CourseSchedule;
import com.example.student.entity.Enrollment;
import com.example.student.entity.Teacher;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.CourseScheduleMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.security.DataScope;
import com.example.student.util.DictUtil;
import com.example.student.vo.CourseScheduleVO;
import com.example.student.vo.MyCourseVO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 小程序「本人已选课程」只读查询。
 * <p>
 * 数据范围<b>只</b>来自 {@link DataScope#currentStudentId()}（即当前登录账号绑定的学生档案），
 * 不接受任何前端传入的学生标识；且<b>不</b>调用 {@code countActiveByCourse}，
 * 从结构上杜绝把选课人数等管理侧字段带给学生端。
 */
@Service
public class MiniCourseService {

    /** 选课记录状态：1 已选。 */
    private static final int ENROLL_STATUS_ACTIVE = 1;

    private final DataScope dataScope;
    private final EnrollmentMapper enrollmentMapper;
    private final CourseMapper courseMapper;
    private final TeacherMapper teacherMapper;
    private final CourseScheduleMapper courseScheduleMapper;

    public MiniCourseService(DataScope dataScope,
                             EnrollmentMapper enrollmentMapper,
                             CourseMapper courseMapper,
                             TeacherMapper teacherMapper,
                             CourseScheduleMapper courseScheduleMapper) {
        this.dataScope = dataScope;
        this.enrollmentMapper = enrollmentMapper;
        this.courseMapper = courseMapper;
        this.teacherMapper = teacherMapper;
        this.courseScheduleMapper = courseScheduleMapper;
    }

    /**
     * 当前登录学生的已选课程（含上课时间段）。
     * 非学生角色 403；学生未绑定档案 403（沿用既有文案）。
     */
    public List<MyCourseVO> myCourses() {
        Long studentId = dataScope.currentStudentId();

        // 仅本人「已选」记录；deleted = 0 由 MyBatis-Plus 逻辑删除自动附加
        List<Enrollment> enrollments = enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getStudentId, studentId)
                .eq(Enrollment::getStatus, ENROLL_STATUS_ACTIVE));
        if (enrollments.isEmpty()) {
            return List.of();
        }

        Map<Long, LocalDateTime> enrollTimes = new HashMap<>();
        for (Enrollment enrollment : enrollments) {
            if (enrollment.getCourseId() != null) {
                enrollTimes.putIfAbsent(enrollment.getCourseId(), enrollment.getEnrollTime());
            }
        }
        if (enrollTimes.isEmpty()) {
            return List.of();
        }

        // 只按本人选修的课程 id 批查询，不做全表扫描（区别于 /api/enrollments/available）
        List<Course> courses = courseMapper.selectBatchIds(enrollTimes.keySet());
        if (courses.isEmpty()) {
            return List.of();
        }
        courses.sort(bySemesterDescThenCourseNoAsc());

        Map<Long, String> teacherNames = loadTeacherNames(courses);
        Map<Long, List<CourseScheduleVO>> schedules = loadSchedules(courses);

        return courses.stream()
                .map(course -> new MyCourseVO(
                        course.getId(),
                        course.getCourseNo(),
                        course.getCourseName(),
                        course.getCredit(),
                        course.getHours(),
                        course.getTeacherId(),
                        course.getTeacherId() == null ? null : teacherNames.get(course.getTeacherId()),
                        course.getSemester(),
                        course.getCourseType(),
                        DictUtil.courseType(course.getCourseType()),
                        enrollTimes.get(course.getId()),
                        schedules.getOrDefault(course.getId(), List.of())))
                .toList();
    }

    /** selectBatchIds 不保证顺序，课程排序在 Java 侧完成，保证结果稳定可测。 */
    private Comparator<Course> bySemesterDescThenCourseNoAsc() {
        return Comparator
                .comparing(Course::getSemester,
                        Comparator.nullsLast(Comparator.<String>reverseOrder()))
                .thenComparing(Course::getCourseNo,
                        Comparator.nullsLast(Comparator.<String>naturalOrder()));
    }

    private Map<Long, String> loadTeacherNames(List<Course> courses) {
        Set<Long> teacherIds = courses.stream()
                .map(Course::getTeacherId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (teacherIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = new HashMap<>();
        for (Teacher teacher : teacherMapper.selectBatchIds(teacherIds)) {
            names.put(teacher.getId(), teacher.getName());
        }
        return names;
    }

    private Map<Long, List<CourseScheduleVO>> loadSchedules(List<Course> courses) {
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        if (courseIds.isEmpty()) {
            return Map.of();
        }
        List<CourseSchedule> rows = courseScheduleMapper.selectList(Wrappers.<CourseSchedule>lambdaQuery()
                .in(CourseSchedule::getCourseId, courseIds)
                .orderByAsc(CourseSchedule::getWeekday)
                .orderByAsc(CourseSchedule::getStartSection));
        Map<Long, List<CourseScheduleVO>> grouped = new LinkedHashMap<>();
        for (CourseSchedule row : rows) {
            grouped.computeIfAbsent(row.getCourseId(), key -> new ArrayList<>())
                    .add(new CourseScheduleVO(row.getWeekday(), row.getStartSection(), row.getEndSection()));
        }
        return grouped;
    }
}
