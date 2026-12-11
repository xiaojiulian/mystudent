package com.example.student.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.entity.Clazz;
import com.example.student.entity.Course;
import com.example.student.entity.Enrollment;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.vo.UserInfoVO;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 数据范围解析：把当前登录角色翻译为查询可用的范围条件（FR-AUTH-04 / BR-9）。
 * 所有过滤在此集中，避免各 service 重复遗漏。
 */
@Component
public class DataScope {

    /** 选课记录状态：1 已选。 */
    private static final int ENROLL_STATUS_ACTIVE = 1;

    private final CourseMapper courseMapper;
    private final ClazzMapper clazzMapper;
    private final StudentMapper studentMapper;
    private final EnrollmentMapper enrollmentMapper;

    public DataScope(CourseMapper courseMapper,
                     ClazzMapper clazzMapper,
                     StudentMapper studentMapper,
                     EnrollmentMapper enrollmentMapper) {
        this.courseMapper = courseMapper;
        this.clazzMapper = clazzMapper;
        this.studentMapper = studentMapper;
        this.enrollmentMapper = enrollmentMapper;
    }

    /**
     * 当前学生用户绑定的学生档案 id；未绑定则 403（Q-1 默认口径）。
     */
    public Long currentStudentId() {
        UserContext.requireStudent();
        UserInfoVO user = UserContext.get();
        if (user == null || user.refId() == null) {
            throw new BusinessException(403, "当前账号未绑定学生档案，请联系管理员");
        }
        return user.refId();
    }

    /**
     * 当前教师用户绑定的教师档案 id；未绑定则 403。
     */
    public Long currentTeacherId() {
        UserContext.requireTeacher();
        UserInfoVO user = UserContext.get();
        if (user == null || user.refId() == null) {
            throw new BusinessException(403, "当前账号未绑定教师档案，请联系管理员");
        }
        return user.refId();
    }

    /**
     * 教师所授课程 id 集合。
     */
    public Set<Long> teacherCourseIds(Long teacherId) {
        return courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                        .eq(Course::getTeacherId, teacherId)
                        .select(Course::getId))
                .stream().map(Course::getId).collect(Collectors.toSet());
    }

    /**
     * 教师任班主任的班级 id 集合。
     */
    public Set<Long> teacherClazzIds(Long teacherId) {
        return clazzMapper.selectList(Wrappers.<Clazz>lambdaQuery()
                        .eq(Clazz::getHeadTeacherId, teacherId)
                        .select(Clazz::getId))
                .stream().map(Clazz::getId).collect(Collectors.toSet());
    }

    /**
     * 教师可见的学生 id 集合：所辖班级（任班主任）∪ 所授课程的在选学生（FR-AUTH-04 / D-3）。
     * 明细类接口据此判断「所辖」；集合为空表示教师无任何可见学生。
     */
    public Set<Long> teacherStudentIds(Long teacherId) {
        Set<Long> studentIds = new HashSet<>();
        Set<Long> clazzIds = teacherClazzIds(teacherId);
        if (!clazzIds.isEmpty()) {
            studentMapper.selectList(Wrappers.<Student>lambdaQuery()
                            .in(Student::getClazzId, clazzIds)
                            .select(Student::getId))
                    .forEach(student -> studentIds.add(student.getId()));
        }
        Set<Long> courseIds = teacherCourseIds(teacherId);
        if (!courseIds.isEmpty()) {
            enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                            .in(Enrollment::getCourseId, courseIds)
                            .eq(Enrollment::getStatus, ENROLL_STATUS_ACTIVE)
                            .select(Enrollment::getStudentId))
                    .forEach(enrollment -> studentIds.add(enrollment.getStudentId()));
        }
        return studentIds;
    }

    /**
     * 教师是否为指定班级的班主任（班级名单等班级级明细的「所辖」口径）。
     */
    public boolean teacherOwnsClazz(Long teacherId, Long clazzId) {
        return clazzId != null && teacherClazzIds(teacherId).contains(clazzId);
    }
}
