package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.dto.AccountDTO;
import com.example.student.entity.Student;
import com.example.student.entity.SysUser;
import com.example.student.entity.Teacher;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.StudentMapper;
import com.example.student.mapper.SysUserMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.security.UserContext;
import com.example.student.service.AccountService;
import com.example.student.vo.AccountVO;
import com.example.student.vo.PageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 账号管理（仅 ADMIN，FR-AUTH-05）：创建 / 修改 / 停用 / 重置密码 / 角色与档案绑定。
 */
@Service
public class AccountServiceImpl implements AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountServiceImpl.class);

    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_TEACHER = "TEACHER";
    private static final String ROLE_STUDENT = "STUDENT";

    private final SysUserMapper sysUserMapper;
    private final TeacherMapper teacherMapper;
    private final StudentMapper studentMapper;
    private final PasswordEncoder passwordEncoder;

    public AccountServiceImpl(SysUserMapper sysUserMapper,
                              TeacherMapper teacherMapper,
                              StudentMapper studentMapper,
                              PasswordEncoder passwordEncoder) {
        this.sysUserMapper = sysUserMapper;
        this.teacherMapper = teacherMapper;
        this.studentMapper = studentMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public PageResult<AccountVO> pageQuery(long page, long size, String keyword, String role, Integer status) {
        UserContext.requireAdmin();
        Page<SysUser> result = sysUserMapper.selectPage(new Page<>(page, size),
                Wrappers.<SysUser>lambdaQuery()
                        .and(StringUtils.hasText(keyword), wrapper -> wrapper
                                .like(SysUser::getUsername, keyword)
                                .or()
                                .like(SysUser::getRealName, keyword))
                        .eq(StringUtils.hasText(role), SysUser::getRole, role)
                        .eq(status != null, SysUser::getStatus, status)
                        .orderByDesc(SysUser::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional
    public AccountVO create(AccountDTO dto) {
        UserContext.requireAdmin();
        if (!StringUtils.hasText(dto.password())) {
            throw new BusinessException(400, "新建账号必须设置初始密码");
        }
        if (sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.username())) > 0) {
            throw new BusinessException(409, "登录名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(dto.username());
        user.setPassword(passwordEncoder.encode(dto.password()));
        user.setRealName(dto.realName());
        user.setRole(dto.role());
        user.setStatus(dto.status() == null ? 1 : dto.status());
        applyBindings(user, dto);
        sysUserMapper.insert(user);
        log.info("Account created by {}: username={} role={}", UserContext.getUserId(), dto.username(), dto.role());
        return toVO(user);
    }

    @Override
    @Transactional
    public AccountVO update(Long id, AccountDTO dto) {
        UserContext.requireAdmin();
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "账号不存在");
        }
        if (!user.getUsername().equals(dto.username())
                && sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.username())) > 0) {
            throw new BusinessException(409, "登录名已存在");
        }
        user.setUsername(dto.username());
        user.setRealName(dto.realName());
        user.setRole(dto.role());
        if (dto.status() != null) {
            user.setStatus(dto.status());
        }
        applyBindings(user, dto);
        sysUserMapper.updateById(user);
        return toVO(user);
    }

    @Override
    @Transactional
    public void setStatus(Long id, Integer status) {
        UserContext.requireAdmin();
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(400, "状态取值不合法");
        }
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "账号不存在");
        }
        if (Objects.equals(user.getId(), UserContext.getUserId()) && status == 0) {
            throw new BusinessException(409, "不能停用当前登录账号");
        }
        SysUser update = new SysUser();
        update.setId(id);
        update.setStatus(status);
        sysUserMapper.updateById(update);
        log.info("Account status changed by {}: id={} status={}", UserContext.getUserId(), id, status);
    }

    @Override
    @Transactional
    public void resetPassword(Long id, String newPassword) {
        UserContext.requireAdmin();
        if (!StringUtils.hasText(newPassword) || newPassword.length() < 6) {
            throw new BusinessException(400, "新密码长度需在 6-50 位之间");
        }
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "账号不存在");
        }
        SysUser update = new SysUser();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(newPassword));
        sysUserMapper.updateById(update);
        log.info("Password reset by {}: id={}", UserContext.getUserId(), id);
    }

    private void applyBindings(SysUser user, AccountDTO dto) {
        if (ROLE_TEACHER.equals(dto.role())) {
            if (dto.teacherId() == null || teacherMapper.selectById(dto.teacherId()) == null) {
                throw new BusinessException("教师角色必须绑定有效的教师档案");
            }
            user.setTeacherId(dto.teacherId());
            user.setStudentId(null);
        } else if (ROLE_STUDENT.equals(dto.role())) {
            if (dto.studentId() == null || studentMapper.selectById(dto.studentId()) == null) {
                throw new BusinessException("学生角色必须绑定有效的学生档案");
            }
            user.setStudentId(dto.studentId());
            user.setTeacherId(null);
        } else if (ROLE_ADMIN.equals(dto.role())) {
            user.setTeacherId(null);
            user.setStudentId(null);
        } else {
            throw new BusinessException(400, "角色取值不合法");
        }
    }

    private List<AccountVO> toVOList(List<SysUser> users) {
        if (users.isEmpty()) {
            return List.of();
        }
        Set<Long> teacherIds = users.stream().map(SysUser::getTeacherId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> studentIds = users.stream().map(SysUser::getStudentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Teacher> teachers = teacherIds.isEmpty() ? Map.of()
                : teacherMapper.selectBatchIds(teacherIds).stream()
                .collect(Collectors.toMap(Teacher::getId, Function.identity(), (a, b) -> a));
        Map<Long, Student> students = studentIds.isEmpty() ? Map.of()
                : studentMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity(), (a, b) -> a));
        return users.stream()
                .map(user -> new AccountVO(
                        user.getId(),
                        user.getUsername(),
                        user.getRealName(),
                        user.getRole(),
                        roleLabel(user.getRole()),
                        user.getStatus(),
                        user.getTeacherId(),
                        user.getTeacherId() == null ? null : nameOf(teachers.get(user.getTeacherId())),
                        user.getStudentId(),
                        user.getStudentId() == null ? null : nameOf(students.get(user.getStudentId())),
                        user.getCreatedAt()))
                .toList();
    }

    private AccountVO toVO(SysUser user) {
        return toVOList(List.of(user)).get(0);
    }

    private static String nameOf(Teacher teacher) {
        return teacher == null ? null : teacher.getName();
    }

    private static String nameOf(Student student) {
        return student == null ? null : student.getName();
    }

    private static String roleLabel(String role) {
        return switch (role) {
            case ROLE_ADMIN -> "管理员";
            case ROLE_TEACHER -> "教师";
            case ROLE_STUDENT -> "学生";
            default -> "未知";
        };
    }
}
