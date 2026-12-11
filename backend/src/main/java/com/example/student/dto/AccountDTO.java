package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "账号新增/修改请求")
public record AccountDTO(
        @NotBlank(message = "登录名不能为空")
        @Size(max = 50, message = "登录名长度不能超过 50")
        String username,

        @Size(min = 6, max = 50, message = "密码长度需在 6-50 位之间")
        String password,

        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名长度不能超过 50")
        String realName,

        @NotBlank(message = "角色不能为空")
        @Pattern(regexp = "ADMIN|TEACHER|STUDENT", message = "角色取值不合法")
        String role,

        Integer status,

        /** TEACHER 角色需绑定教师档案 */
        Long teacherId,

        /** STUDENT 角色需绑定学生档案 */
        Long studentId
) {
}
