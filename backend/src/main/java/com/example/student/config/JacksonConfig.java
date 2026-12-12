package com.example.student.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;

/**
 * 统一 java.time 的请求 / 响应格式。
 *
 * <p>背景：{@code spring.jackson.date-format} 只对 {@code java.util.Date} 生效，
 * {@code java.time.LocalDateTime} 仍走 JavaTimeModule 默认的 ISO-8601（形如
 * {@code 2026-12-13T00:00:00}）。而前端 el-date-picker 统一以
 * {@code value-format="YYYY-MM-DD HH:mm:ss"} 提交（见 MyLeaveView / CourseView），
 * 两者不一致会让 {@code POST /api/leaves} 之类的请求反序列化失败并报 400。
 *
 * <p>这里显式注册编解码器：
 * <ul>
 *   <li>序列化固定输出 {@code yyyy-MM-dd HH:mm:ss}；</li>
 *   <li>反序列化同时接受 {@code yyyy-MM-dd HH:mm:ss} 与 ISO-8601
 *       （{@code T} 分隔、可省略秒、可带毫秒、可只给日期），保证既有调用方不受影响。</li>
 * </ul>
 */
@Configuration
public class JacksonConfig {

    /** 响应与请求的规范格式（与 application.yml 的 jackson.date-format 声明一致）。 */
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 宽松入参格式：日期 + 可选「时:分[:秒[.毫秒]]」。 */
    private static final DateTimeFormatter LENIENT_DATE_TIME = new DateTimeFormatterBuilder()
            .append(DateTimeFormatter.ISO_LOCAL_DATE)
            .appendLiteral(' ')
            .appendValue(ChronoField.HOUR_OF_DAY, 2)
            .appendLiteral(':')
            .appendValue(ChronoField.MINUTE_OF_HOUR, 2)
            .optionalStart()
            .appendLiteral(':')
            .appendValue(ChronoField.SECOND_OF_MINUTE, 2)
            .optionalEnd()
            .optionalStart()
            .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true)
            .optionalEnd()
            .toFormatter();

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer localDateTimeFormatCustomizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("localDateTimeFormat");
            module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer());
            module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer());
            builder.modulesToInstall(module);
        };
    }

    /** 输出 `yyyy-MM-dd HH:mm:ss`。 */
    static class LocalDateTimeSerializer extends JsonSerializer<LocalDateTime> {
        @Override
        public void serialize(LocalDateTime value, com.fasterxml.jackson.core.JsonGenerator gen,
                              SerializerProvider serializers) throws IOException {
            gen.writeString(DATE_TIME.format(value));
        }
    }

    /** 接受 `yyyy-MM-dd HH:mm:ss` 与 ISO-8601；空串按 null 处理，非法值仍抛错（→ 400）。 */
    static class LocalDateTimeDeserializer extends JsonDeserializer<LocalDateTime> {
        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context)
                throws IOException {
            String text = parser.getText();
            if (text == null || text.trim().isEmpty()) {
                return null;
            }
            return parse(text.trim());
        }

        private LocalDateTime parse(String raw) {
            String normalized = raw.indexOf('T') >= 0 ? raw.replace('T', ' ') : raw;
            int separator = normalized.indexOf(' ');
            if (separator < 0) {
                // 只给日期：按当日 00:00:00 处理
                return LocalDate.parse(normalized, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay();
            }
            try {
                return LocalDateTime.parse(normalized, LENIENT_DATE_TIME);
            } catch (DateTimeParseException ex) {
                throw new DateTimeParseException(
                        "日期时间格式应为 yyyy-MM-dd HH:mm:ss，实际为「" + raw + "」", raw, ex.getErrorIndex(), ex);
            }
        }
    }
}
