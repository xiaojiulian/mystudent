package com.example.student.security;

import com.example.student.exception.BusinessException;
import com.example.student.vo.UserInfoVO;

/**
 * 当前请求登录用户上下文。
 */
public final class UserContext {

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

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 仅允许管理员执行敏感操作（如删除）。
     */
    public static void requireAdmin() {
        UserInfoVO user = HOLDER.get();
        if (user == null) {
            throw new BusinessException(401, "未登录");
        }
        if (!"ADMIN".equals(user.role())) {
            throw new BusinessException(403, "仅管理员可执行该操作");
        }
    }
}
