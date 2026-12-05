package com.ziyuan77.web.util;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Date/time helpers.  The site always renders Beijing time (UTC+8), exactly like
 * the original implementation which used {@code pytz.timezone('Asia/Shanghai')}.
 */
public final class DateTimes {

    public static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private DateTimes() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(BEIJING);
    }

    /** {@code 2025-01-11 13:37:00} */
    public static String dateTime() {
        return now().format(DATE_TIME);
    }

    /** {@code 13:37:00} */
    public static String time() {
        return now().format(TIME);
    }

    public static String format(LocalDateTime value) {
        return value == null ? null : value.format(DATE_TIME);
    }
}
