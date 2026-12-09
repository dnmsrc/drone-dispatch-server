package com.skyshow.dispatch.common;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 接口层日期入参解析。
 *
 * <p>把「YYYY-MM-DD 字符串 → LocalDate」的解析与报错口径收在一处：Controller 不再直接调用
 * 业务层的静态方法，各接口也不必各写一套 try/catch。解析失败统一抛
 * {@link BusinessException}(400)，由 GlobalExceptionHandler 转成标准错误响应。
 */
public final class Dates {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private Dates() {
    }

    /**
     * 解析 YYYY-MM-DD，格式非法或为 null 统一抛 400。
     *
     * @throws BusinessException 400 日期格式错误
     */
    public static LocalDate parseDate(String date) {
        try {
            return LocalDate.parse(date, DATE_FMT);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new BusinessException(400, "日期格式错误，应为 YYYY-MM-DD");
        }
    }
}