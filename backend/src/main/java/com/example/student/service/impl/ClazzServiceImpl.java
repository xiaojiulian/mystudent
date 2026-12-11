package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.ClazzDTO;
import com.example.student.entity.Clazz;
import com.example.student.entity.Student;
import com.example.student.entity.Teacher;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.service.ClazzService;
import com.example.student.vo.ClazzVO;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.StudentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ClazzServiceImpl extends ServiceImpl<ClazzMapper, Clazz> implements ClazzService {

    private final TeacherMapper teacherMapper;
    private final StudentMapper studentMapper;
    private final DataScope dataScope;

    public ClazzServiceImpl(TeacherMapper teacherMapper, StudentMapper studentMapper, DataScope dataScope) {
        this.teacherMapper = teacherMapper;
        this.studentMapper = studentMapper;
        this.dataScope = dataScope;
    }

    @Override
    public PageResult<ClazzVO> pageQuery(long page, long size, String keyword, Integer grade) {
        Page<Clazz> result = page(new Page<>(page, size), Wrappers.<Clazz>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Clazz::getClassName, keyword)
                        .or()
                        .like(Clazz::getClassNo, keyword)
                        .or()
                        .like(Clazz::getMajor, keyword))
                .eq(grade != null, Clazz::getGrade, grade)
                .orderByDesc(Clazz::getGrade)
                .orderByAsc(Clazz::getClassNo));

        Map<Long, Long> studentCounts = studentCounts();
        List<ClazzVO> records = result.getRecords().stream()
                .map(clazz -> toVO(clazz, studentCounts.getOrDefault(clazz.getId(), 0L)))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public ClazzVO detail(Long id) {
        Clazz clazz = getById(id);
        if (clazz == null) {
            throw new BusinessException(404, "班级不存在");
        }
        return toVO(clazz, studentCounts().getOrDefault(id, 0L));
    }

    @Override
    @Transactional
    public ClazzVO create(ClazzDTO dto) {
        ensureClassNoUnique(dto.classNo(), null);
        ensureTeacherExists(dto.headTeacherId());
        Clazz clazz = new Clazz();
        apply(clazz, dto);
        save(clazz);
        return detail(clazz.getId());
    }

    @Override
    @Transactional
    public ClazzVO update(Long id, ClazzDTO dto) {
        Clazz clazz = getById(id);
        if (clazz == null) {
            throw new BusinessException(404, "班级不存在");
        }
        ensureClassNoUnique(dto.classNo(), id);
        ensureTeacherExists(dto.headTeacherId());
        apply(clazz, dto);
        updateById(clazz);
        return detail(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Clazz clazz = getById(id);
        if (clazz == null) {
            throw new BusinessException(404, "班级不存在");
        }
        long studentCount = studentMapper.selectCount(Wrappers.<Student>lambdaQuery()
                .eq(Student::getClazzId, id));
        if (studentCount > 0) {
            throw new BusinessException("该班级仍有 " + studentCount + " 名学生，请先调整学生班级");
        }
        removeById(id);
    }

    @Override
    public List<OptionVO> options() {
        List<Clazz> clazzes = list(Wrappers.<Clazz>lambdaQuery()
                .orderByDesc(Clazz::getGrade)
                .orderByAsc(Clazz::getClassNo)
                .last("LIMIT 200"));
        return clazzes.stream()
                .map(clazz -> OptionVO.of(clazz.getId(), clazz.getClassName(),
                        clazz.getGrade() + "级 · " + clazz.getMajor()))
                .toList();
    }

    @Override
    @Transactional
    public int assign(Long clazzId, List<Long> studentIds) {
        if (getById(clazzId) == null) {
            throw new BusinessException(404, "班级不存在");
        }
        if (studentIds == null || studentIds.isEmpty()) {
            return 0;
        }
        int updated = 0;
        List<Student> students = studentMapper.selectBatchIds(studentIds);
        if (students.size() != studentIds.size()) {
            throw new BusinessException("存在无效的学生记录");
        }
        for (Student student : students) {
            student.setClazzId(clazzId);
            studentMapper.updateById(student);
            updated++;
        }
        return updated;
    }

    @Override
    public List<StudentVO> students(Long clazzId) {
        Clazz clazz = getById(clazzId);
        if (clazz == null) {
            throw new BusinessException(404, "班级不存在");
        }
        // 数据范围（FR-AUTH-04 / D-3）：学生无权；教师仅限所辖班级（本人任班主任的班级）
        if (UserContext.isStudent()) {
            throw new BusinessException(403, "无权查看班级名单");
        }
        if (UserContext.isTeacher()) {
            Long teacherId = dataScope.currentTeacherId();
            if (!dataScope.teacherOwnsClazz(teacherId, clazzId)) {
                throw new BusinessException(403, "无权查看该班级名单");
            }
        }
        return studentMapper.selectList(Wrappers.<Student>lambdaQuery()
                        .eq(Student::getClazzId, clazzId)
                        .orderByAsc(Student::getStudentNo))
                .stream()
                .map(student -> new StudentVO(
                        student.getId(),
                        student.getStudentNo(),
                        student.getName(),
                        student.getGender(),
                        student.getBirthday(),
                        student.getClazzId(),
                        clazz.getClassName(),
                        student.getPhone(),
                        student.getEmail(),
                        student.getEnrollmentDate(),
                        student.getStatus(),
                        student.getAddress(),
                        student.getCreatedAt()))
                .toList();
    }

    private Map<Long, Long> studentCounts() {
        Map<Long, Long> counts = new java.util.HashMap<>();
        for (Map<String, Object> row : studentMapper.countByClazz(null)) {
            // 别名统一 snake_case：MySQL 保留列标签大小写，H2（DATABASE_TO_LOWER）会小写化，两者取同一键
            Object id = row.get("clazz_id");
            Object value = row.get("value");
            if (id instanceof Number idNumber && value instanceof Number valueNumber) {
                counts.put(idNumber.longValue(), valueNumber.longValue());
            }
        }
        return counts;
    }

    private void ensureClassNoUnique(String classNo, Long excludeId) {
        long count = count(Wrappers.<Clazz>lambdaQuery()
                .eq(Clazz::getClassNo, classNo)
                .ne(excludeId != null, Clazz::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(409, "班级编号已存在");
        }
    }

    private void ensureTeacherExists(Long headTeacherId) {
        if (headTeacherId != null && teacherMapper.selectById(headTeacherId) == null) {
            throw new BusinessException("所选班主任不存在");
        }
    }

    private void apply(Clazz clazz, ClazzDTO dto) {
        clazz.setClassNo(dto.classNo());
        clazz.setClassName(dto.className());
        clazz.setMajor(dto.major());
        clazz.setGrade(dto.grade());
        clazz.setHeadTeacherId(dto.headTeacherId());
    }

    private ClazzVO toVO(Clazz clazz, long studentCount) {
        String teacherName = null;
        if (clazz.getHeadTeacherId() != null) {
            Teacher teacher = teacherMapper.selectById(clazz.getHeadTeacherId());
            teacherName = teacher == null ? null : teacher.getName();
        }
        return new ClazzVO(
                clazz.getId(),
                clazz.getClassNo(),
                clazz.getClassName(),
                clazz.getMajor(),
                clazz.getGrade(),
                clazz.getHeadTeacherId(),
                teacherName,
                studentCount,
                clazz.getCreatedAt()
        );
    }
}
