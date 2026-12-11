package com.example.student.security;

import com.example.student.exception.BusinessException;
import com.example.student.vo.UserInfoVO;

/**
 * 当前请求登录用户上下文。
 */
public final class UserContext {

    public static final String ADMIN = "ADMIN";
    public static final String TEACHER = "TEACHER";
    public static final String STUDENT = "STUDENT";

    private static final ThreadLocal<UserInfoVO> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(UserInfoVO user) {
        HOLDER.set(user);
    }

    public static UserInfoVO get() {
        return HOLDER.get();
    }

    public static Long getUserId() {
        UserInfoVO user = HOLDER.get();
        return user == null ? null : user.id();
    }

    public static String currentRole() {
        UserInfoVO user = HOLDER.get();
        return user == null ? null : user.role();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 仅允许管理员执行敏感操作（如删除 / 停用 / 重置密码）。
     */
    public static void requireAdmin() {
        requireAnyOf(ADMIN);
    }

    public static void requireTeacher() {
        requireAnyOf(TEACHER);
    }

    public static void requireStudent() {
        requireAnyOf(STUDENT);
    }

    /**
     * 当前用户角色须为给定角色之一，否则 403。
     */
    public static void requireAnyOf(String... roles) {
        UserInfoVO user = HOLDER.get();
        if (user == null) {
            throw new BusinessException(401, "未登录");
        }
        for (String role : roles) {
            if (role.equals(user.role())) {
                return;
            }
        }
        throw new BusinessException(403, "无权执行该操作");
    }

    public static boolean isAdmin() {
        return ADMIN.equals(currentRole());
    }

    public static boolean isTeacher() {
        return TEACHER.equals(currentRole());
    }

    public static boolean isStudent() {
        return STUDENT.equals(currentRole());
    }
}
