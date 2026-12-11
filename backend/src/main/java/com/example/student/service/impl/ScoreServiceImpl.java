package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.ScoreDTO;
import com.example.student.entity.Course;
import com.example.student.entity.Score;
import com.example.student.entity.ScoreLog;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.ScoreLogMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.service.ScoreService;
import com.example.student.util.GpaCalc;
import com.example.student.util.ScoreCalc;
import com.example.student.vo.ChartItemVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.ScoreLogVO;
import com.example.student.vo.ScoreReportVO;
import com.example.student.vo.ScoreStatsVO;
import com.example.student.vo.ScoreVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ScoreServiceImpl extends ServiceImpl<ScoreMapper, Score> implements ScoreService {

    private final StudentMapper studentMapper;
    private final CourseMapper courseMapper;
    private final ScoreLogMapper scoreLogMapper;
    private final DataScope dataScope;

    public ScoreServiceImpl(StudentMapper studentMapper,
                            CourseMapper courseMapper,
                            ScoreLogMapper scoreLogMapper,
                            DataScope dataScope) {
        this.studentMapper = studentMapper;
        this.courseMapper = courseMapper;
        this.scoreLogMapper = scoreLogMapper;
        this.dataScope = dataScope;
    }

    @Override
    public PageResult<ScoreVO> pageQuery(long page, long size, String keyword, Long courseId,
                                         String examTerm, Long clazzId) {
        if (UserContext.isStudent()) {
            throw new BusinessException(403, "无权访问成绩管理列表");
        }
        Set<Long> courseScope = courseScopeForTeacher();
        if (courseScope != null && courseScope.isEmpty()) {
            return new PageResult<>(List.of(), 0, page, size);
        }
        Set<Long> studentIds = resolveStudentIds(keyword, clazzId);
        if (studentIds != null && studentIds.isEmpty()) {
            return new PageResult<>(List.of(), 0, page, size);
        }
        Page<Score> result = page(new Page<>(page, size), Wrappers.<Score>lambdaQuery()
                .in(studentIds != null, Score::getStudentId, studentIds)
                .in(courseScope != null, Score::getCourseId, courseScope)
                .eq(courseId != null, Score::getCourseId, courseId)
                .eq(StringUtils.hasText(examTerm), Score::getExamTerm, examTerm)
                .orderByDesc(Score::getExamTerm)
                .orderByDesc(Score::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional
    public ScoreVO create(ScoreDTO dto) {
        ensureReferences(dto);
        ensureWritable(dto.courseId());
        ensureScoreRange(dto.score());
        ensureNotDuplicated(dto, null);
        Score score = new Score();
        apply(score, dto);
        score.setUpdatedBy(UserContext.getUserId());
        score.setUpdatedByName(currentUserName());
        save(score);
        return toVOList(List.of(score)).get(0);
    }

    @Override
    @Transactional
    public ScoreVO update(Long id, ScoreDTO dto) {
        Score score = getById(id);
        if (score == null) {
            throw new BusinessException(404, "成绩记录不存在");
        }
        ensureReferences(dto);
        ensureWritable(score.getCourseId());
        // F-3：修改可携带新的 courseId，必须同时校验新归属，防止把成绩改挂到他人课程
        ensureWritable(dto.courseId());
        ensureScoreRange(dto.score());
        ensureNotDuplicated(dto, id);
        BigDecimal before = score.getScore();
        apply(score, dto);
        score.setUpdatedBy(UserContext.getUserId());
        score.setUpdatedByName(currentUserName());
        updateById(score);
        // BR-4 / BD-2：仅修改产生留痕，与更新同一事务
        if (before == null || score.getScore() == null || before.compareTo(score.getScore()) != 0) {
            ScoreLog log = new ScoreLog();
            log.setScoreId(score.getId());
            log.setBeforeValue(before);
            log.setAfterValue(score.getScore());
            log.setOperatorId(UserContext.getUserId());
            log.setOperatorName(currentUserName());
            scoreLogMapper.insert(log);
        }
        return toVOList(List.of(score)).get(0);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (getById(id) == null) {
            throw new BusinessException(404, "成绩记录不存在");
        }
        removeById(id);
    }

    @Override
    public List<ScoreVO> byStudent(Long studentId) {
        Long targetStudentId = studentId;
        if (UserContext.isStudent()) {
            Long own = dataScope.currentStudentId();
            if (!own.equals(studentId)) {
                throw new BusinessException(403, "仅能查看本人成绩");
            }
            targetStudentId = own;
        }
        if (studentMapper.selectById(targetStudentId) == null) {
            throw new BusinessException(404, "学生不存在");
        }
        Set<Long> courseScope = courseScopeForTeacher();
        List<Score> scores = list(Wrappers.<Score>lambdaQuery()
                .eq(Score::getStudentId, targetStudentId)
                .in(courseScope != null, Score::getCourseId, courseScope)
                .orderByDesc(Score::getExamTerm)
                .orderByDesc(Score::getId));
        return toVOList(scores);
    }

    @Override
    public List<String> terms() {
        return list(Wrappers.<Score>lambdaQuery()
                .select(Score::getExamTerm)
                .groupBy(Score::getExamTerm)
                .orderByDesc(Score::getExamTerm))
                .stream()
                .map(Score::getExamTerm)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public ScoreStatsVO stats(Long courseId, Long clazzId, String examTerm) {
        Set<Long> courseScope = courseScopeForTeacher();
        if (UserContext.isStudent()) {
            throw new BusinessException(403, "无权访问成绩统计");
        }
        List<Long> courseIds = courseScope == null ? null : List.copyOf(courseScope);
        Map<String, Object> summary = baseMapper.summary(null, courseId, clazzId, examTerm, courseIds);
        long total = longOf(summary, "total");
        long passed = longOf(summary, "passed");
        BigDecimal sum = decimalOf(summary, "sum_score");
        BigDecimal average = ScoreCalc.average(sum, total);
        BigDecimal passRate = ScoreCalc.passRate(passed, total);

        List<ChartItemVO> distribution = buildDistribution(
                baseMapper.statsDistribution(courseId, clazzId, examTerm, courseIds));
        List<ScoreStatsVO.RankItem> ranking = buildRanking(
                baseMapper.ranking(courseId, clazzId, examTerm, courseIds));
        return new ScoreStatsVO(average, passRate, total, passed, distribution, ranking);
    }

    @Override
    public List<ScoreLogVO> logs(Long scoreId) {
        Score score = getById(scoreId);
        if (score == null) {
            throw new BusinessException(404, "成绩记录不存在");
        }
        if (UserContext.isStudent() && !dataScope.currentStudentId().equals(score.getStudentId())) {
            throw new BusinessException(403, "仅能查看本人成绩变更");
        }
        if (UserContext.isTeacher()) {
            ensureWritable(score.getCourseId());
        }
        return scoreLogMapper.selectList(Wrappers.<ScoreLog>lambdaQuery()
                        .eq(ScoreLog::getScoreId, scoreId)
                        .orderByDesc(ScoreLog::getId))
                .stream()
                .map(log -> new ScoreLogVO(log.getId(), log.getScoreId(), log.getBeforeValue(),
                        log.getAfterValue(), log.getOperatorId(), log.getOperatorName(), log.getCreatedAt()))
                .toList();
    }

    @Override
    public ScoreReportVO me() {
        Long studentId = dataScope.currentStudentId();
        List<ScoreVO> scores = byStudent(studentId);
        List<BigDecimal> credits = new ArrayList<>();
        List<BigDecimal> values = new ArrayList<>();
        BigDecimal totalCredit = BigDecimal.ZERO;
        for (ScoreVO vo : scores) {
            if (vo.score() == null) {
                continue;
            }
            credits.add(vo.credit());
            values.add(vo.score());
            if (vo.credit() != null) {
                totalCredit = totalCredit.add(vo.credit());
            }
        }
        return new ScoreReportVO(GpaCalc.gpa(credits, values), totalCredit, scores);
    }

    private Set<Long> courseScopeForTeacher() {
        if (!UserContext.isTeacher()) {
            return null;
        }
        return dataScope.teacherCourseIds(dataScope.currentTeacherId());
    }

    private void ensureWritable(Long courseId) {
        if (!UserContext.isTeacher()) {
            return;
        }
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException("所选课程不存在");
        }
        if (!dataScope.currentTeacherId().equals(course.getTeacherId())) {
            throw new BusinessException(403, "仅能维护本人所授课程的成绩");
        }
    }

    private void ensureScoreRange(BigDecimal score) {
        if (score == null || score.compareTo(BigDecimal.ZERO) < 0
                || score.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException(400, "成绩必须在 0-100 之间");
        }
    }

    private String currentUserName() {
        return UserContext.get() == null ? null : UserContext.get().realName();
    }

    private List<ChartItemVO> buildDistribution(List<Map<String, Object>> rows) {
        Map<String, Long> buckets = new LinkedHashMap<>();
        for (String bucket : ScoreCalc.BUCKETS) {
            buckets.put(bucket, 0L);
        }
        for (Map<String, Object> row : rows) {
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

    private List<ScoreStatsVO.RankItem> buildRanking(List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> studentIds = rows.stream()
                .map(row -> longOrNull(row, "student_id"))
                .filter(Objects::nonNull)
                .toList();
        Map<Long, Student> students = studentIds.isEmpty() ? Map.of()
                : studentMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity(), (a, b) -> a));
        List<BigDecimal> scores = rows.stream().map(row -> decimalOf(row, "score")).toList();
        int[] ranks = ScoreCalc.ranks(scores);
        List<ScoreStatsVO.RankItem> items = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Long studentId = longOrNull(rows.get(i), "student_id");
            Student student = studentId == null ? null : students.get(studentId);
            items.add(new ScoreStatsVO.RankItem(
                    studentId,
                    student == null ? null : student.getStudentNo(),
                    student == null ? null : student.getName(),
                    scores.get(i),
                    ranks[i]));
        }
        return items;
    }

    private Set<Long> resolveStudentIds(String keyword, Long clazzId) {
        if (!StringUtils.hasText(keyword) && clazzId == null) {
            return null;
        }
        List<Student> students = studentMapper.selectList(Wrappers.<Student>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Student::getName, keyword)
                        .or()
                        .like(Student::getStudentNo, keyword))
                .eq(clazzId != null, Student::getClazzId, clazzId)
                .select(Student::getId));
        return students.stream().map(Student::getId).collect(Collectors.toSet());
    }

    private void ensureReferences(ScoreDTO dto) {
        if (studentMapper.selectById(dto.studentId()) == null) {
            throw new BusinessException("所选学生不存在");
        }
        if (courseMapper.selectById(dto.courseId()) == null) {
            throw new BusinessException("所选课程不存在");
        }
    }

    private void ensureNotDuplicated(ScoreDTO dto, Long excludeId) {
        long count = count(Wrappers.<Score>lambdaQuery()
                .eq(Score::getStudentId, dto.studentId())
                .eq(Score::getCourseId, dto.courseId())
                .eq(Score::getExamTerm, dto.examTerm())
                .ne(excludeId != null, Score::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(409, "该学生在此课程与学期下已有成绩记录");
        }
    }

    private void apply(Score score, ScoreDTO dto) {
        score.setStudentId(dto.studentId());
        score.setCourseId(dto.courseId());
        score.setScore(dto.score());
        score.setExamTerm(dto.examTerm());
        score.setRemark(dto.remark());
    }

    private List<ScoreVO> toVOList(List<Score> scores) {
        if (scores.isEmpty()) {
            return List.of();
        }
        Set<Long> studentIds = scores.stream().map(Score::getStudentId).collect(Collectors.toSet());
        Set<Long> courseIds = scores.stream().map(Score::getCourseId).collect(Collectors.toSet());
        Map<Long, Student> students = studentMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity(), (a, b) -> a));
        Map<Long, Course> courses = courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity(), (a, b) -> a));
        return scores.stream().map(score -> {
            Student student = students.get(score.getStudentId());
            Course course = courses.get(score.getCourseId());
            return new ScoreVO(
                    score.getId(),
                    score.getStudentId(),
                    student == null ? null : student.getStudentNo(),
                    student == null ? null : student.getName(),
                    score.getCourseId(),
                    course == null ? null : course.getCourseNo(),
                    course == null ? null : course.getCourseName(),
                    course == null ? null : course.getCredit(),
                    score.getScore(),
                    score.getExamTerm(),
                    score.getRemark(),
                    score.getUpdatedByName(),
                    score.getCreatedAt()
            );
        }).toList();
    }

    private static long longOf(Map<String, Object> row, String key) {
        Long value = longOrNull(row, key);
        return value == null ? 0L : value;
    }

    private static Long longOrNull(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        return value instanceof Number number ? number.longValue() : null;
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
