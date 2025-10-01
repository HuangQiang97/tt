package tiktoc.leaderboard.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.Locale;

/**
 * 时间戳转换工具类
 */
public final class TimestampConverter {


    private static final DateTimeFormatter YYYYMMDD_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd")
            .withZone(ZoneId.systemDefault());


    private TimestampConverter() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    /**
     * 将时间戳转换为 "yyyyWn" 格式，表示某年的第n周
     */
    public static String toYearAndWeek(long timestamp) {
        Instant instant = Instant.ofEpochMilli(timestamp);
        LocalDate date = instant.atZone(ZoneId.systemDefault()).toLocalDate();
        WeekFields weekFields = WeekFields.of(Locale.getDefault());
        int year = date.getYear();
        int weekOfYear = date.get(weekFields.weekOfYear());
        return year + "W" + weekOfYear;
    }

    /**
     * 将时间戳转换为 "yyyymmdd" 格式
     */
    public static String toYearMonthDay(long timestamp) {
        Instant instant = Instant.ofEpochMilli(timestamp);
        return YYYYMMDD_FORMATTER.format(instant);
    }

    /**
     * 将时间戳转换为 "yyyyMn" 格式，表示某年的第n月
     */
    public static String toYearAndMonth(long timestamp) {
        Instant instant = Instant.ofEpochMilli(timestamp);
        LocalDate date = instant.atZone(ZoneId.systemDefault()).toLocalDate();
        int year = date.getYear();
        int month = date.getMonthValue();
        return year + "M" + month;
    }
}