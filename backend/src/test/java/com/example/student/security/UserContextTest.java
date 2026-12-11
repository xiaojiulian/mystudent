package com.example.student.security;

import com.example.student.exception.BusinessException;
import com.example.student.vo.UserInfoVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserContextTest {

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private void login(String role) {
        UserContext.set(new UserInfoVO(1L, "u", "某人", role, 9L));
    }

    @Test
    void requireAdminRejectsNonAdmin() {
        login(UserContext.TEACHER);
        BusinessException ex = assertThrows(BusinessException.class, UserContext::requireAdmin);
        assertEquals(403, ex.getCode());
    }

    @Test
    void requireAnyOfAcceptsListedRoleAndRejectsOthers() {
        login(UserContext.TEACHER);
        assertDoesNotThrow(() -> UserContext.requireAnyOf(UserContext.ADMIN, UserContext.TEACHER));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> UserContext.requireAnyOf(UserContext.STUDENT));
        assertEquals(403, ex.getCode());
    }

    @Test
    void unauthenticatedIsRejected() {
        BusinessException ex = assertThrows(BusinessException.class, UserContext::requireStudent);
        assertEquals(401, ex.getCode());
    }

    @Test
    void roleHelpersReflectCurrentRole() {
        login(UserContext.STUDENT);
        assertEquals(true, UserContext.isStudent());
        assertEquals(false, UserContext.isAdmin());
    }
}
