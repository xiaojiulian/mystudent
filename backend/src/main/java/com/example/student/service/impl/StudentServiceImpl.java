package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.dto.StudentDTO;
import com.example.student.entity.Clazz;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.service.StudentService;
import com.example.student.vo.OptionVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.StudentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class StudentServiceImpl extends ServiceImpl<StudentMapper, Student> implements StudentService {

    private final ClazzMapper clazzMapper;
    private final DataScope dataScope;
    private final DormAssignmentMapper dormAssignmentMapper;

    public StudentServiceImpl(ClazzMapper clazzMapper, DataScope dataScope,
                              DormAssignmentMapper dormAssignmentMapper) {
        this.clazzMapper = clazzMapper;
        this.dataScope = dataScope;
        this.dormAssignmentMapper = dormAssignmentMapper;
    }

    @Override
    public PageResult<StudentVO> pageQuery(long page, long size, String keyword, Long clazzId, Integer status) {
        // 学生不得访问管理列表（D-3）；教师限所辖班级（BR-9）
        if (UserContext.isStudent()) {
            throw new BusinessException(403, "无权访问学生列表");
        }
        Set<Long> clazzScope = null;
        if (UserContext.isTeacher()) {
            clazzScope = dataScope.teacherClazzIds(dataScope.currentTeacherId());
            if (clazzScope.isEmpty()) {
                return new PageResult<>(List.of(), 0, page, size);
            }
        }
        Page<Student> pageParam = new Page<>(page, size);
        Page<Student> result = page(pageParam, Wrappers.<Student>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Student::getName, keyword)
                        .or()
                        .like(Student::getStudentNo, keyword))
                .eq(clazzId != null, Student::getClazzId, clazzId)
                .in(clazzScope != null, Student::getClazzId, clazzScope)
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
    public StudentVO me() {
        return loadDetail(dataScope.currentStudentId());
    }

    @Override
    public List<StudentVO> exportData(String keyword, Long clazzId, Integer status) {
        if (UserContext.isStudent()) {
            throw new BusinessException(403, "无权导出学生名单");
        }
        Set<Long> clazzScope = null;
        if (UserContext.isTeacher()) {
            clazzScope = dataScope.teacherClazzIds(dataScope.currentTeacherId());
            if (clazzScope.isEmpty()) {
                return List.of();
            }
        }
        List<Student> students = list(Wrappers.<Student>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Student::getName, keyword)
                        .or()
                        .like(Student::getStudentNo, keyword))
                .eq(clazzId != null, Student::getClazzId, clazzId)
                .in(clazzScope != null, Student::getClazzId, clazzScope)
                .eq(status != null, Student::getStatus, status)
                .orderByAsc(Student::getStudentNo)
                .last("LIMIT 10000"));
        Map<Long, String> clazzNames = loadClazzNames(students);
        return students.stream()
                .map(student -> toVO(student, clazzNames.get(student.getClazzId())))
                .toList();
    }

    @Override
    public StudentVO detail(Long id) {
        // 数据范围（FR-AUTH-04 / D-3）：学生仅看本人、教师仅看所辖（所辖班级 ∪ 所授课程在选学生）
        if (UserContext.isStudent()) {
            Long own = dataScope.currentStudentId();
            if (!own.equals(id)) {
                throw new BusinessException(403, "仅能查看本人档案");
            }
        } else if (UserContext.isTeacher()) {
            Set<Long> scope = dataScope.teacherStudentIds(dataScope.currentTeacherId());
            if (!scope.contains(id)) {
                throw new BusinessException(403, "无权查看该学生档案");
            }
        }
        return loadDetail(id);
    }

    /** 越权校验通过后的实体读取（detail/me 共用），不含角色判断。 */
    private StudentVO loadDetail(Long id) {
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
        return loadDetail(student.getId());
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
        return loadDetail(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // BR-17 / C-01 / AC-21：先锁定 student 行，与分配互斥（R-14），
        // 存在在住记录时拒绝删除，避免「已占用床位无住客」的不可恢复状态。
        Long lockedId = baseMapper.lockById(id);
        if (lockedId == null) {
            throw new BusinessException(404, "学生不存在");
        }
        Student student = getById(id);
        if (student == null) {
            throw new BusinessException(404, "学生不存在");
        }
        if (dormAssignmentMapper.countActiveByStudent(id) > 0) {
            throw new BusinessException(409, "该学生仍在住，请先办理退宿");
        }
        // BR-6：仅逻辑删除学生，保留其成绩 / 考勤 / 选课 / 请假历史，不物理删成绩
        removeById(id);
    }

    @Override
    public List<OptionVO> options(String keyword) {
        // 学生无权枚举全校学生下拉（D-3：明细/选项类越权 403）
        if (UserContext.isStudent()) {
            throw new BusinessException(403, "无权枚举学生名单");
        }
        Set<Long> scope = null;
        if (UserContext.isTeacher()) {
            scope = dataScope.teacherStudentIds(dataScope.currentTeacherId());
            if (scope.isEmpty()) {
                return List.of();
            }
        }
        return list(Wrappers.<Student>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Student::getName, keyword)
                        .or()
                        .like(Student::getStudentNo, keyword))
                .in(scope != null, Student::getId, scope)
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
            throw new BusinessException(409, "学号已存在");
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
