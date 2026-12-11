package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "公告视图")
public record AnnouncementVO(
        Long id,
        String title,
        String content,
        Long publisherId,
        String publisherName,
        LocalDateTime publishedAt,
        Integer status,
        String statusLabel,
        @Schema(description = "当前用户是否已读") boolean read,
        @Schema(description = "已读人数") long readCount
) {
}
