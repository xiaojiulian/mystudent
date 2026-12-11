package com.example.student.service.impl;

import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.vo.UserInfoVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 数据范围的门禁行为（FR-AUTH-04 / D-3）：学生访问管理列表 → 403；教师无所辖班级 → 空集。
 */
class StudentServiceScopeTest {

    private final ClazzMapper clazzMapper = mock(ClazzMapper.class);
    private final DataScope dataScope = mock(DataScope.class);
    private final StudentServiceImpl service = new StudentServiceImpl(clazzMapper, dataScope);

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void studentCannotAccessManagementList() {
        UserContext.set(new UserInfoVO(1L, "s", "学生", UserContext.STUDENT, 5L));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.pageQuery(1, 10, null, null, null));
        assertEquals(403, ex.getCode());
    }

    @Test
    void teacherWithoutOwnClassesGetsEmptyPage() {
        UserContext.set(new UserInfoVO(2L, "t", "教师", UserContext.TEACHER, 7L));
        when(dataScope.currentTeacherId()).thenReturn(7L);
        when(dataScope.teacherClazzIds(anyLong())).thenReturn(Set.of());

        var result = service.pageQuery(1, 10, null, null, null);
        assertEquals(0, result.total());
        assertTrue(result.records().isEmpty());
    }

    @Test
    void studentCannotExport() {
        UserContext.set(new UserInfoVO(1L, "s", "学生", UserContext.STUDENT, 5L));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.exportData(null, null, null));
        assertEquals(403, ex.getCode());
    }
}
