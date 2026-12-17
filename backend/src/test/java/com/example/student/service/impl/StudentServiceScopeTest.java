package com.example.student.service.impl;

import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.DormAssignmentMapper;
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
 * 另覆盖 F-2：学生读他人档案 → 403、学生枚举下拉 → 403。
 */
class StudentServiceScopeTest {

    private final ClazzMapper clazzMapper = mock(ClazzMapper.class);
    private final DataScope dataScope = mock(DataScope.class);
    private final DormAssignmentMapper dormAssignmentMapper = mock(DormAssignmentMapper.class);
    private final StudentServiceImpl service =
            new StudentServiceImpl(clazzMapper, dataScope, dormAssignmentMapper);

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

    @Test
    void studentCannotReadOthersDetail() {
        // F-2：学生读他人档案 → 403（不触达 DB）
        UserContext.set(new UserInfoVO(1L, "s", "学生", UserContext.STUDENT, 5L));
        when(dataScope.currentStudentId()).thenReturn(5L);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.detail(6L));
        assertEquals(403, ex.getCode());
    }

    @Test
    void studentCannotEnumerateOptions() {
        // F-2：学生枚举全量学生下拉 → 403
        UserContext.set(new UserInfoVO(1L, "s", "学生", UserContext.STUDENT, 5L));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.options(null));
        assertEquals(403, ex.getCode());
    }
}
