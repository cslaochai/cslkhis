package com.his.common.config;

import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalTimeSerializer;
import com.his.common.jackson.TrimModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.format.DateTimeFormatter;

/**
 * 公共 Jackson 配置：
 * <ul>
 *   <li>注册 {@link TrimModule}（全局 String 字段自动 trim + 黑名单排除）；</li>
 *   <li>统一 JSR-310 时间出参格式。{@code spring.jackson.date-format} 只对
 *       {@code java.util.Date} 生效，管不到 {@code LocalDateTime}，不补这一层
 *       未标 {@code @JsonFormat} 的字段会裸输出 ISO 的 {@code T} 分隔符。</li>
 * </ul>
 *
 * <p>Spring Boot 自动收集容器内所有 Module Bean 并注册到全局 ObjectMapper，
 * 故全应用所有 @RequestBody 的 String 字段都会自动去空格（敏感字段除外）。</p>
 */
@Configuration
public class CommonJacksonConfig {

    /** 全库时间出参口径：日期时间一律空格分隔，禁止 ISO 的 T。 */
    public static final String DATETIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    public static final String DATE_PATTERN = "yyyy-MM-dd";
    public static final String TIME_PATTERN = "HH:mm:ss";

    @Bean
    public TrimModule trimModule() {
        return new TrimModule();
    }

    /**
     * 按类型注册的序列化器仍是上下文相关的：字段上显式标注的
     * {@code @JsonFormat(pattern=...)} 优先级更高，不会被这里覆盖。
     * 只统一出参，入参格式仍由各 DTO 的 {@code @JsonFormat} 约束。
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer javaTimeFormatCustomizer() {
        DateTimeFormatter dateTime = DateTimeFormatter.ofPattern(DATETIME_PATTERN);
        DateTimeFormatter date = DateTimeFormatter.ofPattern(DATE_PATTERN);
        DateTimeFormatter time = DateTimeFormatter.ofPattern(TIME_PATTERN);
        return builder -> builder
                .serializers(new LocalDateTimeSerializer(dateTime))
                .serializers(new LocalDateSerializer(date))
                .serializers(new LocalTimeSerializer(time));
    }
}
