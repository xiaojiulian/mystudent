package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.CourseDTO;
import com.example.student.entity.Course;
import com.example.student.entity.Score;
import com.example.student.entity.Teacher;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.service.CourseService;
import com.example.student.vo.CourseVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class CourseServiceImpl extends ServiceImpl<CourseMapper, Course> implements CourseService {

    private final TeacherMapper teacherMapper;
    private final ScoreMapper scoreMapper;

    public CourseServiceImpl(TeacherMapper teacherMapper, ScoreMapper scoreMapper) {
        this.teacherMapper = teacherMapper;
        this.scoreMapper = scoreMapper;
    }

    @Override
    public PageResult<CourseVO> pageQuery(long page, long size, String keyword, String semester,
                                          Long teacherId, Integer courseType) {
        Page<Course> result = page(new Page<>(page, size), Wrappers.<Course>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Course::getCourseName, keyword)
                        .or()
                        .like(Course::getCourseNo, keyword))
                .eq(StringUtils.hasText(semester), Course::getSemester, semester)
                .eq(teacherId != null, Course::getTeacherId, teacherId)
                .eq(courseType != null, Course::getCourseType, courseType)
                .orderByDesc(Course::getSemester)
                .orderByAsc(Course::getCourseNo));

        Map<Long, String> teacherNames = loadTeacherNames(result.getRecords());
        List<CourseVO> records = result.getRecords().stream()
                .map(course -> toVO(course, teacherNames.get(course.getTeacherId())))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public CourseVO detail(Long id) {
        Course course = getById(id);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        Teacher teacher = course.getTeacherId() == null ? null : teacherMapper.selectById(course.getTeacherId());
        return toVO(course, teacher == null ? null : teacher.getName());
    }

    @Override
    @Transactional
    public CourseVO create(CourseDTO dto) {
        ensureCourseNoUnique(dto.courseNo(), null);
        ensureTeacherExists(dto.teacherId());
        Course course = new Course();
        apply(course, dto);
        save(course);
        return detail(course.getId());
    }

    @Override
    @Transactional
    public CourseVO update(Long id, CourseDTO dto) {
        Course course = getById(id);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        ensureCourseNoUnique(dto.courseNo(), id);
        ensureTeacherExists(dto.teacherId());
        apply(course, dto);
        updateById(course);
        return detail(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Course course = getById(id);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        long scoreCount = scoreMapper.selectCount(Wrappers.<Score>lambdaQuery()
                .eq(Score::getCourseId, id));
        if (scoreCount > 0) {
            throw new BusinessException("该课程已有 " + scoreCount + " 条成绩记录，请先删除成绩");
        }
        removeById(id);
    }

    @Override
    public List<OptionVO> options() {
        return list(Wrappers.<Course>lambdaQuery()
                .orderByAsc(Course::getCourseNo)
                .last("LIMIT 200"))
                .stream()
                .map(course -> OptionVO.of(course.getId(), course.getCourseName(),
                        course.getCourseNo() + " · " + course.getSemester()))
                .toList();
    }

    private Map<Long, String> loadTeacherNames(List<Course> courses) {
        List<Long> teacherIds = courses.stream()
                .map(Course::getTeacherId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (teacherIds.isEmpty()) {
            return Map.of();
        }
        return teacherMapper.selectBatchIds(teacherIds).stream()
                .collect(Collectors.toMap(Teacher::getId, Teacher::getName, (a, b) -> a));
    }

    private void ensureCourseNoUnique(String courseNo, Long excludeId) {
        long count = count(Wrappers.<Course>lambdaQuery()
                .eq(Course::getCourseNo, courseNo)
                .ne(excludeId != null, Course::getId, excludeId));
        if (count > 0) {
            throw new BusinessException("课程编号已存在");
        }
    }

    private void ensureTeacherExists(Long teacherId) {
        if (teacherId != null && teacherMapper.selectById(teacherId) == null) {
            throw new BusinessException("所选教师不存在");
        }
    }

    private void apply(Course course, CourseDTO dto) {
        course.setCourseNo(dto.courseNo());
        course.setCourseName(dto.courseName());
        course.setCredit(dto.credit());
        course.setHours(dto.hours());
        course.setTeacherId(dto.teacherId());
        course.setSemester(dto.semester());
        course.setCourseType(dto.courseType());
    }

    private CourseVO toVO(Course course, String teacherName) {
        return new CourseVO(
                course.getId(),
                course.getCourseNo(),
                course.getCourseName(),
                course.getCredit(),
                course.getHours(),
                course.getTeacherId(),
                teacherName,
                course.getSemester(),
                course.getCourseType(),
                course.getCreatedAt()
        );
    }
}
