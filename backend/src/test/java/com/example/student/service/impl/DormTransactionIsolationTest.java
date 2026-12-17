package com.example.student.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 并发约束守护（design §7.6 / AC-18）。
 *
 * <p>H2 单线程测试无法复现容量超卖，但可以在编译期/单测期锁住「写方法必须 READ_COMMITTED」这一前提，
 * 防止后续重构悄悄退回默认 REPEATABLE READ（真实 MySQL 8.4 已验证：修复前 3 并发可突破容量 2）。</p>
 */
class DormTransactionIsolationTest {

    private static final List<Class<?>> DORM_SERVICES = List.of(
            DormAssignmentServiceImpl.class,
            DormTransferServiceImpl.class,
            DormRoomServiceImpl.class,
            DormBedServiceImpl.class,
            DormBuildingServiceImpl.class
    );

    @Test
    void allDormWriteMethodsUseReadCommitted() {
        int checked = 0;
        for (Class<?> type : DORM_SERVICES) {
            for (Method method : type.getDeclaredMethods()) {
                Transactional transactional = method.getAnnotation(Transactional.class);
                if (transactional == null) {
                    continue;
                }
                checked++;
                assertEquals(Isolation.READ_COMMITTED, transactional.isolation(),
                        type.getSimpleName() + "#" + method.getName());
            }
        }
        assertTrue(checked >= 18, "宿舍写方法数量异常：" + checked);
    }
}
