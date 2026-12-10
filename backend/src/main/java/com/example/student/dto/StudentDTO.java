package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "学生新增/修改请求")
public record StudentDTO(
        @NotBlank(message = "学号不能为空")
        @Size(max = 30, message = "学号长度不能超过 30")
        String studentNo,

        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名长度不能超过 50")
        String name,

        @NotNull(message = "性别不能为空")
        @Min(value = 1, message = "性别取值不合法")
        @Max(value = 2, message = "性别取值不合法")
        Integer gender,

        LocalDate birthday,

        Long clazzId,

        @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @Email(message = "邮箱格式不正确")
        String email,

        LocalDate enrollmentDate,

        @Min(value = 1, message = "状态取值不合法")
        @Max(value = 3, message = "状态取值不合法")
        Integer status,

        @Size(max = 200, message = "地址长度不能超过 200")
        String address
) {
}
