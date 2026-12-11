package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.CourseDTO;
import com.example.student.entity.Course;
import com.example.student.entity.CourseSchedule;
import com.example.student.entity.Score;
import com.example.student.entity.Teacher;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.CourseScheduleMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.service.CourseService;
import com.example.student.util.DictUtil;
import com.example.student.vo.CourseScheduleVO;
import com.example.student.vo.CourseVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class CourseServiceImpl extends ServiceImpl<CourseMapper, Course> implements CourseService {

    private final TeacherMapper teacherMapper;
    private final ScoreMapper scoreMapper;
    private final CourseScheduleMapper courseScheduleMapper;
    private final EnrollmentMapper enrollmentMapper;

    public CourseServiceImpl(TeacherMapper teacherMapper,
                             ScoreMapper scoreMapper,
                             CourseScheduleMapper courseScheduleMapper,
                             EnrollmentMapper enrollmentMapper) {
        this.teacherMapper = teacherMapper;
        this.scoreMapper = scoreMapper;
        this.courseScheduleMapper = courseScheduleMapper;
        this.enrollmentMapper = enrollmentMapper;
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
        Map<Long, List<CourseScheduleVO>> schedules = loadSchedules(result.getRecords());
        List<CourseVO> records = result.getRecords().stream()
                .map(course -> toVO(course, teacherNames.get(course.getTeacherId()),
                        schedules.getOrDefault(course.getId(), List.of()),
                        enrollmentMapper.countActiveByCourse(course.getId())))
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
        return toVO(course, teacher == null ? null : teacher.getName(),
                loadSchedules(List.of(course)).getOrDefault(id, List.of()),
                enrollmentMapper.countActiveByCourse(id));
    }

    @Override
    @Transactional
    public CourseVO create(CourseDTO dto) {
        ensureCourseNoUnique(dto.courseNo(), null);
        ensureTeacherExists(dto.teacherId());
        ensureEnrollWindow(dto);
        Course course = new Course();
        apply(course, dto);
        save(course);
        saveSchedules(course.getId(), dto.schedules());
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
        ensureEnrollWindow(dto);
        apply(course, dto);
        updateById(course);
        saveSchedules(id, dto.schedules());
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

    private Map<Long, List<CourseScheduleVO>> loadSchedules(List<Course> courses) {
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        if (courseIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<CourseScheduleVO>> result = new HashMap<>();
        for (CourseSchedule schedule : courseScheduleMapper.selectList(Wrappers.<CourseSchedule>lambdaQuery()
                .in(CourseSchedule::getCourseId, courseIds)
                .orderByAsc(CourseSchedule::getWeekday)
                .orderByAsc(CourseSchedule::getStartSection))) {
            result.computeIfAbsent(schedule.getCourseId(), key -> new ArrayList<>())
                    .add(new CourseScheduleVO(schedule.getWeekday(), schedule.getStartSection(),
                            schedule.getEndSection()));
        }
        return result;
    }

    private void saveSchedules(Long courseId, List<CourseDTO.ScheduleItem> items) {
        courseScheduleMapper.delete(Wrappers.<CourseSchedule>lambdaQuery()
                .eq(CourseSchedule::getCourseId, courseId));
        if (items == null) {
            return;
        }
        for (CourseDTO.ScheduleItem item : items) {
            if (item.endSection() < item.startSection()) {
                throw new BusinessException(400, "结束节不能小于起始节");
            }
            CourseSchedule schedule = new CourseSchedule();
            schedule.setCourseId(courseId);
            schedule.setWeekday(item.weekday());
            schedule.setStartSection(item.startSection());
            schedule.setEndSection(item.endSection());
            courseScheduleMapper.insert(schedule);
        }
    }

    private void ensureCourseNoUnique(String courseNo, Long excludeId) {
        long count = count(Wrappers.<Course>lambdaQuery()
                .eq(Course::getCourseNo, courseNo)
                .ne(excludeId != null, Course::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(409, "课程编号已存在");
        }
    }

    private void ensureTeacherExists(Long teacherId) {
        if (teacherId != null && teacherMapper.selectById(teacherId) == null) {
            throw new BusinessException("所选教师不存在");
        }
    }

    private void ensureEnrollWindow(CourseDTO dto) {
        if (dto.enrollStart() != null && dto.enrollEnd() != null
                && dto.enrollEnd().isBefore(dto.enrollStart())) {
            throw new BusinessException(400, "选课结束时间不能早于开始时间");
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
        course.setCapacity(dto.capacity() == null ? 0 : dto.capacity());
        course.setEnrollStart(dto.enrollStart());
        course.setEnrollEnd(dto.enrollEnd());
        course.setOpenGrades(StringUtils.hasText(dto.openGrades()) ? dto.openGrades().trim() : null);
    }

    private CourseVO toVO(Course course, String teacherName, List<CourseScheduleVO> schedules,
                          long selectedCount) {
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
                DictUtil.courseType(course.getCourseType()),
                course.getCapacity(),
                selectedCount,
                course.getEnrollStart(),
                course.getEnrollEnd(),
                course.getOpenGrades(),
                schedules,
                course.getCreatedAt()
        );
    }
}
