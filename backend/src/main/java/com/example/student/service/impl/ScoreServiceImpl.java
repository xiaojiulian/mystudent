package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.ScoreDTO;
import com.example.student.entity.Course;
import com.example.student.entity.Score;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.service.ScoreService;
import com.example.student.vo.PageResult;
import com.example.student.vo.ScoreVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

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

    public ScoreServiceImpl(StudentMapper studentMapper, CourseMapper courseMapper) {
        this.studentMapper = studentMapper;
        this.courseMapper = courseMapper;
    }

    @Override
    public PageResult<ScoreVO> pageQuery(long page, long size, String keyword, Long courseId,
                                         String examTerm, Long clazzId) {
        Set<Long> studentIds = resolveStudentIds(keyword, clazzId);
        if (studentIds != null && studentIds.isEmpty()) {
            return new PageResult<>(List.of(), 0, page, size);
        }
        Page<Score> result = page(new Page<>(page, size), Wrappers.<Score>lambdaQuery()
                .in(studentIds != null, Score::getStudentId, studentIds)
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
        ensureNotDuplicated(dto, null);
        Score score = new Score();
        apply(score, dto);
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
        ensureNotDuplicated(dto, id);
        apply(score, dto);
        updateById(score);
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
        if (studentMapper.selectById(studentId) == null) {
            throw new BusinessException(404, "学生不存在");
        }
        return toVOList(list(Wrappers.<Score>lambdaQuery()
                .eq(Score::getStudentId, studentId)
                .orderByDesc(Score::getExamTerm)
                .orderByDesc(Score::getId)));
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
            throw new BusinessException("该学生在此课程与学期下已有成绩记录");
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
                    score.getCreatedAt()
            );
        }).toList();
    }
}
