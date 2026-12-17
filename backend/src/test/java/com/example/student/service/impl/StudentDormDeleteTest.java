package com.example.student.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.DormAssignmentMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.DataScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 删除学生前置校验（BR-17 / C-01 / AC-21，D-15b）：
 * 存在在住记录 → 409 且不删除；仅有历史记录/无记录 → 允许逻辑删除。
 */
class StudentDormDeleteTest {

    private StudentMapper studentMapper;
    private DormAssignmentMapper dormAssignmentMapper;
    private StudentServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        studentMapper = mock(StudentMapper.class);
        dormAssignmentMapper = mock(DormAssignmentMapper.class);
        service = new StudentServiceImpl(mock(ClazzMapper.class), mock(DataScope.class),
                dormAssignmentMapper);
        injectBaseMapper(service, studentMapper);
    }

    private static void injectBaseMapper(StudentServiceImpl target, StudentMapper mapper) throws Exception {
        Field field = ServiceImpl.class.getDeclaredField("baseMapper");
        field.setAccessible(true);
        field.set(target, mapper);
    }

    private Student student() {
        Student student = new Student();
        student.setId(1L);
        student.setStudentNo("20240001");
        student.setName("王浩然");
        student.setGender(1);
        student.setStatus(1);
        return student;
    }

    @Test
    void deleteRejectedWhenStudentHasActiveAssignment() {
        when(studentMapper.lockById(1L)).thenReturn(1L);
        when(studentMapper.selectById(1L)).thenReturn(student());
        when(dormAssignmentMapper.countActiveByStudent(1L)).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(1L));
        assertEquals(409, ex.getCode());
        assertEquals("该学生仍在住，请先办理退宿", ex.getMessage());
        verify(studentMapper, never()).deleteById(any(Student.class));
    }

    @Test
    void deleteAllowedWhenOnlyHistoryExists() {
        when(studentMapper.lockById(1L)).thenReturn(1L);
        when(studentMapper.selectById(1L)).thenReturn(student());
        when(dormAssignmentMapper.countActiveByStudent(1L)).thenReturn(0L);

        service.delete(1L);

        verify(studentMapper).deleteById(any(Student.class));
    }

    @Test
    void deleteMissingStudentReturns404() {
        when(studentMapper.lockById(1L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(1L));
        assertEquals(404, ex.getCode());
        assertEquals("学生不存在", ex.getMessage());
        verify(studentMapper, never()).deleteById(any(Student.class));
    }
}
