package com.example.student.service;

import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.vo.ChartItemVO;
import com.example.student.vo.DashboardOverviewVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final StudentMapper studentMapper;
    private final TeacherMapper teacherMapper;
    private final ClazzMapper clazzMapper;
    private final CourseMapper courseMapper;
    private final ScoreMapper scoreMapper;

    public DashboardService(StudentMapper studentMapper,
                            TeacherMapper teacherMapper,
                            ClazzMapper clazzMapper,
                            CourseMapper courseMapper,
                            ScoreMapper scoreMapper) {
        this.studentMapper = studentMapper;
        this.teacherMapper = teacherMapper;
        this.clazzMapper = clazzMapper;
        this.courseMapper = courseMapper;
        this.scoreMapper = scoreMapper;
    }

    public DashboardOverviewVO overview() {
        long studentCount = studentMapper.selectCount(null);
        long teacherCount = teacherMapper.selectCount(null);
        long courseCount = courseMapper.selectCount(null);
        long clazzCount = clazzMapper.selectCount(null);
        long scoreCount = scoreMapper.countAll();
        BigDecimal averageScore = scoreMapper.averageScore().setScale(2, RoundingMode.HALF_UP);
        long passed = scoreMapper.countPassed();
        BigDecimal passRate = scoreCount == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(passed * 100.0 / scoreCount).setScale(1, RoundingMode.HALF_UP);
        return new DashboardOverviewVO(studentCount, teacherCount, courseCount, clazzCount,
                scoreCount, averageScore, passRate);
    }

    /**
     * 成绩分段分布，固定按 90-100、80-89、70-79、60-69、0-59 顺序返回。
     */
    public List<ChartItemVO> scoreDistribution() {
        Map<String, Long> buckets = new LinkedHashMap<>();
        buckets.put("90-100", 0L);
        buckets.put("80-89", 0L);
        buckets.put("70-79", 0L);
        buckets.put("60-69", 0L);
        buckets.put("0-59", 0L);
        for (Map<String, Object> row : scoreMapper.scoreDistribution()) {
            String name = String.valueOf(row.get("name"));
            Object value = row.get("value");
            if (value instanceof Number number) {
                buckets.put(name, number.longValue());
            }
        }
        List<ChartItemVO> items = new ArrayList<>();
        buckets.forEach((name, value) -> items.add(ChartItemVO.of(name, value)));
        return items;
    }

    public List<ChartItemVO> classDistribution() {
        return toChartItems(studentMapper.countByClazz());
    }

    public List<ChartItemVO> enrollmentTrend() {
        return toChartItems(studentMapper.countByEnrollmentYear());
    }

    public List<ChartItemVO> courseTypeDistribution() {
        return toChartItems(courseMapper.countByType());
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
}
