package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.StudentDTO;
import com.example.student.entity.Clazz;
import com.example.student.entity.Score;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.service.StudentService;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.StudentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StudentServiceImpl extends ServiceImpl<StudentMapper, Student> implements StudentService {

    private final ClazzMapper clazzMapper;
    private final ScoreMapper scoreMapper;

    public StudentServiceImpl(ClazzMapper clazzMapper, ScoreMapper scoreMapper) {
        this.clazzMapper = clazzMapper;
        this.scoreMapper = scoreMapper;
    }

    @Override
    public PageResult<StudentVO> pageQuery(long page, long size, String keyword, Long clazzId, Integer status) {
        Page<Student> pageParam = new Page<>(page, size);
        Page<Student> result = page(pageParam, Wrappers.<Student>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Student::getName, keyword)
                        .or()
                        .like(Student::getStudentNo, keyword))
                .eq(clazzId != null, Student::getClazzId, clazzId)
                .eq(status != null, Student::getStatus, status)
                .orderByDesc(Student::getCreatedAt)
                .orderByDesc(Student::getId));

        Map<Long, String> clazzNames = loadClazzNames(result.getRecords());
        List<StudentVO> records = result.getRecords().stream()
                .map(student -> toVO(student, clazzNames.get(student.getClazzId())))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public StudentVO detail(Long id) {
        Student student = getById(id);
        if (student == null) {
            throw new BusinessException(404, "学生不存在");
        }
        Clazz clazz = student.getClazzId() == null ? null : clazzMapper.selectById(student.getClazzId());
        return toVO(student, clazz == null ? null : clazz.getClassName());
    }

    @Override
    @Transactional
    public StudentVO create(StudentDTO dto) {
        ensureStudentNoUnique(dto.studentNo(), null);
        ensureClazzExists(dto.clazzId());
        Student student = new Student();
        apply(student, dto);
        save(student);
        return detail(student.getId());
    }

    @Override
    @Transactional
    public StudentVO update(Long id, StudentDTO dto) {
        Student student = getById(id);
        if (student == null) {
            throw new BusinessException(404, "学生不存在");
        }
        ensureStudentNoUnique(dto.studentNo(), id);
        ensureClazzExists(dto.clazzId());
        apply(student, dto);
        updateById(student);
        return detail(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Student student = getById(id);
        if (student == null) {
            throw new BusinessException(404, "学生不存在");
        }
        removeById(id);
        scoreMapper.delete(Wrappers.<Score>lambdaQuery().eq(Score::getStudentId, id));
    }

    @Override
    public List<OptionVO> options(String keyword) {
        return list(Wrappers.<Student>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Student::getName, keyword)
                        .or()
                        .like(Student::getStudentNo, keyword))
                .orderByAsc(Student::getStudentNo)
                .last("LIMIT 100"))
                .stream()
                .map(student -> OptionVO.of(student.getId(), student.getName(), student.getStudentNo()))
                .toList();
    }

    private Map<Long, String> loadClazzNames(List<Student> students) {
        List<Long> clazzIds = students.stream()
                .map(Student::getClazzId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (clazzIds.isEmpty()) {
            return Map.of();
        }
        return clazzMapper.selectBatchIds(clazzIds).stream()
                .collect(Collectors.toMap(Clazz::getId, Clazz::getClassName, (a, b) -> a));
    }

    private void ensureStudentNoUnique(String studentNo, Long excludeId) {
        long count = count(Wrappers.<Student>lambdaQuery()
                .eq(Student::getStudentNo, studentNo)
                .ne(excludeId != null, Student::getId, excludeId));
        if (count > 0) {
            throw new BusinessException("学号已存在");
        }
    }

    private void ensureClazzExists(Long clazzId) {
        if (clazzId != null && clazzMapper.selectById(clazzId) == null) {
            throw new BusinessException("所选班级不存在");
        }
    }

    private void apply(Student student, StudentDTO dto) {
        student.setStudentNo(dto.studentNo());
        student.setName(dto.name());
        student.setGender(dto.gender());
        student.setBirthday(dto.birthday());
        student.setClazzId(dto.clazzId());
        student.setPhone(dto.phone());
        student.setEmail(dto.email());
        student.setEnrollmentDate(dto.enrollmentDate());
        student.setStatus(dto.status() == null ? 1 : dto.status());
        student.setAddress(dto.address());
    }

    private StudentVO toVO(Student student, String clazzName) {
        return new StudentVO(
                student.getId(),
                student.getStudentNo(),
                student.getName(),
                student.getGender(),
                student.getBirthday(),
                student.getClazzId(),
                clazzName,
                student.getPhone(),
                student.getEmail(),
                student.getEnrollmentDate(),
                student.getStatus(),
                student.getAddress(),
                student.getCreatedAt()
        );
    }
}
