package com.example.student.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.entity.Course;
import com.example.student.entity.Enrollment;
import com.example.student.entity.Score;
import com.example.student.entity.Student;
import com.example.student.mapper.AttendanceMapper;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.util.ScoreCalc;
import com.example.student.vo.ChartItemVO;
import com.example.student.vo.DashboardOverviewVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 统计看板：口径统一见 design §9（D-1 / D-5），并按角色限定范围（FR-STAT-07）。
 */
@Service
public class DashboardService {

    private static final String SCOPE_SCHOOL = "SCHOOL";
    private static final String SCOPE_TEACHER = "TEACHER";
    private static final String SCOPE_STUDENT = "STUDENT";

    private final StudentMapper studentMapper;
    private final TeacherMapper teacherMapper;
    private final ClazzMapper clazzMapper;
    private final CourseMapper courseMapper;
    private final ScoreMapper scoreMapper;
    private final AttendanceMapper attendanceMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final DataScope dataScope;

    public DashboardService(StudentMapper studentMapper,
                            TeacherMapper teacherMapper,
                            ClazzMapper clazzMapper,
                            CourseMapper courseMapper,
                            ScoreMapper scoreMapper,
                            AttendanceMapper attendanceMapper,
                            EnrollmentMapper enrollmentMapper,
                            DataScope dataScope) {
        this.studentMapper = studentMapper;
        this.teacherMapper = teacherMapper;
        this.clazzMapper = clazzMapper;
        this.courseMapper = courseMapper;
        this.scoreMapper = scoreMapper;
        this.attendanceMapper = attendanceMapper;
        this.enrollmentMapper = enrollmentMapper;
        this.dataScope = dataScope;
    }

    public DashboardOverviewVO overview() {
        if (UserContext.isTeacher()) {
            return teacherOverview();
        }
        if (UserContext.isStudent()) {
            return studentOverview();
        }
        return schoolOverview();
    }

    private DashboardOverviewVO schoolOverview() {
        long studentCount = studentMapper.countActive();
        long teacherCount = teacherMapper.selectCount(null);
        long courseCount = courseMapper.selectCount(null);
        long clazzCount = clazzMapper.selectCount(null);
        long scoreCount = scoreMapper.countAll();
        BigDecimal averageScore = scale(scoreMapper.averageScore());
        BigDecimal passRate = ScoreCalc.passRate(scoreMapper.countPassed(), scoreCount);
        BigDecimal today = todayRate(null);
        return new DashboardOverviewVO(studentCount, teacherCount, courseCount, clazzCount,
                scoreCount, averageScore, passRate, today, SCOPE_SCHOOL);
    }

    private DashboardOverviewVO teacherOverview() {
        Long teacherId = dataScope.currentTeacherId();
        Set<Long> courseIds = dataScope.teacherCourseIds(teacherId);
        Set<Long> clazzIds = dataScope.teacherClazzIds(teacherId);
        List<Long> courseIdList = List.copyOf(courseIds);
        List<Long> clazzIdList = List.copyOf(clazzIds);
        Map<String, Object> summary = courseIds.isEmpty()
                ? Map.of() : scoreMapper.summary(null, null, null, null, courseIdList);
        long scoreCount = longOf(summary, "total");
        BigDecimal averageScore = ScoreCalc.average(decimalOf(summary, "sum_score"), scoreCount);
        BigDecimal passRate = ScoreCalc.passRate(longOf(summary, "passed"), scoreCount);
        long studentCount = clazzIds.isEmpty() ? 0 : studentMapper.countActiveInClazzes(clazzIdList);
        BigDecimal today = todayRate(courseIds.isEmpty() ? List.of(-1L) : courseIdList);
        return new DashboardOverviewVO(studentCount, 0, courseIds.size(), clazzIds.size(),
                scoreCount, averageScore, passRate, today, SCOPE_TEACHER);
    }

    private DashboardOverviewVO studentOverview() {
        Long studentId = dataScope.currentStudentId();
        long courseCount = enrollmentMapper.countActiveByStudent(studentId);
        long scoreCount = scoreMapper.selectCount(Wrappers.<Score>lambdaQuery()
                .eq(Score::getStudentId, studentId));
        Map<String, Object> summary = scoreMapper.summary(studentId, null, null, null, null);
        BigDecimal averageScore = ScoreCalc.average(decimalOf(summary, "sum_score"), scoreCount);
        BigDecimal passRate = ScoreCalc.passRate(longOf(summary, "passed"), scoreCount);
        BigDecimal today = todayRateForStudent(studentId);
        return new DashboardOverviewVO(1, 0, courseCount, 0, scoreCount,
                averageScore, passRate, today, SCOPE_STUDENT);
    }

    private BigDecimal todayRate(List<Long> courseIds) {
        List<Long> scoped = courseIds != null && courseIds.isEmpty() ? List.of(-1L) : courseIds;
        Map<String, Object> today = attendanceMapper.todaySummary(LocalDate.now(), scoped);
        long attend = longOf(today, "attend");
        long total = longOf(today, "total");
        return ScoreCalc.attendanceRate(attend, 0, 0, total - attend);
    }

    private BigDecimal todayRateForStudent(Long studentId) {
        Map<String, Object> summary = attendanceMapper.summary(studentId, null, null, null,
                LocalDate.now(), LocalDate.now());
        return ScoreCalc.attendanceRate(longOf(summary, "attend"), longOf(summary, "late_count"),
                longOf(summary, "leave_count"), longOf(summary, "absent"));
    }

    /**
     * 成绩分段分布，固定按 90-100、80-89、70-79、60-69、0-59 顺序返回。
     */
    public List<ChartItemVO> scoreDistribution() {
        List<Long> courseIds = scopedCourseIds();
        Map<String, Long> buckets = emptyBuckets();
        for (Map<String, Object> row : scoreMapper.statsDistribution(null, null, null, courseIds)) {
            String name = String.valueOf(row.get("name"));
            Object value = row.get("value");
            if (value instanceof Number number && buckets.containsKey(name)) {
                buckets.put(name, number.longValue());
            }
        }
        List<ChartItemVO> items = new ArrayList<>();
        buckets.forEach((name, value) -> items.add(ChartItemVO.of(name, value)));
        return items;
    }

    public List<ChartItemVO> classDistribution() {
        if (UserContext.isStudent()) {
            return List.of();
        }
        if (UserContext.isTeacher()) {
            Set<Long> clazzIds = dataScope.teacherClazzIds(dataScope.currentTeacherId());
            if (clazzIds.isEmpty()) {
                return List.of();
            }
            return toChartItems(studentMapper.countByClazz(List.copyOf(clazzIds)));
        }
        return toChartItems(studentMapper.countByClazz(null));
    }

    public List<ChartItemVO> enrollmentTrend() {
        if (!UserContext.isAdmin()) {
            return List.of();
        }
        return toChartItems(studentMapper.countByEnrollmentYear());
    }

    public List<ChartItemVO> courseTypeDistribution() {
        List<Long> courseIds = scopedCourseIds();
        if (courseIds != null && courseIds.isEmpty()) {
            return List.of();
        }
        return toChartItems(courseMapper.countByType(courseIds));
    }

    /**
     * 当前角色的课程范围：ADMIN 不限（null），TEACHER 限所授，STUDENT 限已选课程。
     */
    private List<Long> scopedCourseIds() {
        if (UserContext.isAdmin()) {
            return null;
        }
        if (UserContext.isTeacher()) {
            return List.copyOf(dataScope.teacherCourseIds(dataScope.currentTeacherId()));
        }
        Long studentId = dataScope.currentStudentId();
        return enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStudentId, studentId)
                        .eq(Enrollment::getStatus, 1)
                        .select(Enrollment::getCourseId))
                .stream()
                .map(Enrollment::getCourseId)
                .toList();
    }

    private Map<String, Long> emptyBuckets() {
        Map<String, Long> buckets = new LinkedHashMap<>();
        for (String bucket : ScoreCalc.BUCKETS) {
            buckets.put(bucket, 0L);
        }
        return buckets;
    }

    private List<ChartItemVO> toChartItems(List<Map<String, Object>> rows) {
        List<ChartItemVO> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Object name = row.get("name");
            Object value = row.get("value");
            if (name != null && value instanceof Number number) {
                items.add(ChartItemVO.of(String.valueOf(name), number));
            }
        }
        return items;
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static long longOf(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private static BigDecimal decimalOf(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return null;
    }
}
