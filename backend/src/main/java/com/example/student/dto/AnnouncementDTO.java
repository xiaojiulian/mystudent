package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "公告发布/修改请求")
public record AnnouncementDTO(
        @NotBlank(message = "标题不能为空")
        @Size(max = 100, message = "标题长度不能超过 100")
        String title,

        @NotBlank(message = "内容不能为空")
        String content
) {
}
