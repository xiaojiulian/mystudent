package com.example.student.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 方法级角色门：仅允许指定角色调用。由 {@link AuthorizationInterceptor} 读取校验。
 * 仅做粗粒度角色门，数据范围过滤仍由 service 层负责。
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    String[] value();
}
