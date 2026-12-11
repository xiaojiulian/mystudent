package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.TeacherDTO;
import com.example.student.entity.Course;
import com.example.student.entity.Teacher;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.service.TeacherService;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.TeacherVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class TeacherServiceImpl extends ServiceImpl<TeacherMapper, Teacher> implements TeacherService {

    private final CourseMapper courseMapper;

    public TeacherServiceImpl(CourseMapper courseMapper) {
        this.courseMapper = courseMapper;
    }

    @Override
    public PageResult<TeacherVO> pageQuery(long page, long size, String keyword, String department) {
        Page<Teacher> result = page(new Page<>(page, size), Wrappers.<Teacher>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Teacher::getName, keyword)
                        .or()
                        .like(Teacher::getTeacherNo, keyword))
                .eq(StringUtils.hasText(department), Teacher::getDepartment, department)
                .orderByDesc(Teacher::getCreatedAt)
                .orderByDesc(Teacher::getId));
        List<TeacherVO> records = result.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public TeacherVO detail(Long id) {
        Teacher teacher = getById(id);
        if (teacher == null) {
            throw new BusinessException(404, "教师不存在");
        }
        return toVO(teacher);
    }

    @Override
    @Transactional
    public TeacherVO create(TeacherDTO dto) {
        ensureTeacherNoUnique(dto.teacherNo(), null);
        Teacher teacher = new Teacher();
        apply(teacher, dto);
        save(teacher);
        return detail(teacher.getId());
    }

    @Override
    @Transactional
    public TeacherVO update(Long id, TeacherDTO dto) {
        Teacher teacher = getById(id);
        if (teacher == null) {
            throw new BusinessException(404, "教师不存在");
        }
        ensureTeacherNoUnique(dto.teacherNo(), id);
        apply(teacher, dto);
        updateById(teacher);
        return detail(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Teacher teacher = getById(id);
        if (teacher == null) {
            throw new BusinessException(404, "教师不存在");
        }
        long courseCount = courseMapper.selectCount(Wrappers.<Course>lambdaQuery()
                .eq(Course::getTeacherId, id));
        if (courseCount > 0) {
            throw new BusinessException("该教师仍有 " + courseCount + " 门课程，请先调整课程后再删除");
        }
        removeById(id);
    }

    @Override
    public List<OptionVO> options() {
        return list(Wrappers.<Teacher>lambdaQuery()
                .orderByAsc(Teacher::getTeacherNo)
                .last("LIMIT 200"))
                .stream()
                .map(teacher -> OptionVO.of(teacher.getId(), teacher.getName(),
                        teacher.getDepartment() == null ? teacher.getTeacherNo()
                                : teacher.getTeacherNo() + " · " + teacher.getDepartment()))
                .toList();
    }

    private void ensureTeacherNoUnique(String teacherNo, Long excludeId) {
        long count = count(Wrappers.<Teacher>lambdaQuery()
                .eq(Teacher::getTeacherNo, teacherNo)
                .ne(excludeId != null, Teacher::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(409, "工号已存在");
        }
    }

    private void apply(Teacher teacher, TeacherDTO dto) {
        teacher.setTeacherNo(dto.teacherNo());
        teacher.setName(dto.name());
        teacher.setGender(dto.gender());
        teacher.setTitle(dto.title());
        teacher.setDepartment(dto.department());
        teacher.setPhone(dto.phone());
        teacher.setEmail(dto.email());
    }

    private TeacherVO toVO(Teacher teacher) {
        return new TeacherVO(
                teacher.getId(),
                teacher.getTeacherNo(),
                teacher.getName(),
                teacher.getGender(),
                teacher.getTitle(),
                teacher.getDepartment(),
                teacher.getPhone(),
                teacher.getEmail(),
                teacher.getCreatedAt()
        );
    }
}
