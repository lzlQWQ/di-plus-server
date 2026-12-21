package com.diluxue.diplus.base.common.util;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * 系统日期时间入口，统一使用上海时区，避免受部署机器默认时区影响。
 * 仅围绕 LocalDate、LocalTime 和 LocalDateTime 提供获取、格式化、解析及计算操作。
 *
 * @author lzl
 * @since 2026/09/11
 */
public final class DateUtil {

    /** 系统业务时区标识，也可用于要求字符串常量的注解。 */
    public static final String TIME_ZONE_ID = "Asia/Shanghai";

    /** 系统业务时区，用于日期时间获取及本地时间与绝对时间点的转换。 */
    public static final ZoneId ZONE_ID = ZoneId.of(TIME_ZONE_ID);

    /**
     * 阻止实例化，仅提供静态日期时间能力。
     * 执行流程：私有构造入口 -> 不创建业务状态。
     */
    private DateUtil() {
    }

    /**
     * 获取系统业务时区下的当前日期。
     * 执行流程：使用统一时区读取系统时钟 -> 返回当前年月日。
     *
     * @return 上海时区下的当前日期
     */
    public static LocalDate today() {
        // 显式指定业务时区，保证日期不随服务器默认时区变化。
        return LocalDate.now(ZONE_ID);
    }

    /**
     * 获取系统业务时区下的当前时间。
     * 执行流程：使用统一时区读取系统时钟 -> 返回当前时分秒及纳秒。
     *
     * @return 上海时区下的当前时间，不包含日期
     */
    public static LocalTime nowTime() {
        // 显式指定业务时区，返回业务所在地的当前钟表时间。
        return LocalTime.now(ZONE_ID);
    }

    /**
     * 获取系统业务时区下的当前日期时间。
     * 执行流程：使用统一时区读取系统时钟 -> 返回当前日期时间。
     *
     * @return 上海时区下的当前日期时间，返回类型自身不携带时区
     */
    public static LocalDateTime now() {
        // 显式指定业务时区，为业务记录提供一致的当前日期时间。
        return LocalDateTime.now(ZONE_ID);
    }

    /**
     * 按已有格式规则格式化日期时间。
     * 执行流程：读取格式枚举 -> 格式化日期时间 -> 返回文本。
     *
     * @param time 待格式化的日期时间
     * @param formatterEnum 项目统一格式规则
     * @return 格式化文本
     * @throws NullPointerException 任一参数为空时抛出
     * @throws java.time.DateTimeException 格式要求的字段不可用时抛出
     */
    public static String format(LocalDateTime time, DateFormatterEnum formatterEnum) {
        // 复用统一格式枚举，保持现有导出水印等文本格式。
        return time.format(formatterEnum.getFormatter());
    }

    /**
     * 按已有格式规则格式化日期。
     * 执行流程：读取格式枚举 -> 格式化日期 -> 返回文本。
     *
     * @param date 待格式化的日期
     * @param formatterEnum 项目统一日期格式规则
     * @return 格式化文本
     * @throws NullPointerException 任一参数为空时抛出
     * @throws java.time.DateTimeException 格式要求时间等日期不包含的字段时抛出
     */
    public static String format(LocalDate date, DateFormatterEnum formatterEnum) {
        // 沿用日期格式规则，保持单据按日或月分组的键值格式。
        return date.format(formatterEnum.getFormatter());
    }

    /**
     * 按已有格式规则解析日期时间文本。
     * 执行流程：读取格式枚举 -> 解析文本 -> 返回本地日期时间。
     *
     * @param time 待解析文本
     * @param formatterEnum 项目统一日期时间格式规则
     * @return 解析后的日期时间，不附加时区转换
     * @throws NullPointerException 任一参数为空时抛出
     * @throws java.time.format.DateTimeParseException 文本无法按指定规则解析时抛出
     */
    public static LocalDateTime parse(String time, DateFormatterEnum formatterEnum) {
        // 复用原解析规则，避免迁移改变文本解释方式。
        return LocalDateTime.parse(time, formatterEnum.getFormatter());
    }

    /**
     * 按已有格式规则解析日期文本。
     * 执行流程：读取格式枚举 -> 解析文本 -> 返回本地日期。
     *
     * @param time 待解析文本
     * @param formatterEnum 项目统一日期格式规则
     * @return 解析后的日期
     * @throws NullPointerException 任一参数为空时抛出
     * @throws java.time.format.DateTimeParseException 文本无法按指定规则解析时抛出
     */
    public static LocalDate parseDate(String time, DateFormatterEnum formatterEnum) {
        // 按统一日期格式读取文本，不依赖部署机器的时区。
        return LocalDate.parse(time, formatterEnum.getFormatter());
    }

    /**
     * 严格解析正年份的年月日文本，不改变既有宽松解析入口。
     * 执行流程：使用统一年月日格式解析 -> 校验正年份和格式回写；
     * 空值、非法日历或格式偏差返回空 -> 合法日期返回解析值。
     * @param text 原始文本，不裁剪空白
     * @return 精确匹配年月日且年份为正的日期；非法输入返回空
     */
    public static LocalDate parseStrictDate(String text) {
        if (text == null) {
            return null;
        }
        try {
            // 回写检查拒绝 SMART 模式对非法月份天数的自动修正。
            LocalDate parsed = parseDate(text, DateFormatterEnum.YMD);
            // 正年份和原文精确一致共同维持既有导入契约。
            return parsed.getYear() > 0 && format(parsed, DateFormatterEnum.YMD).equals(text) ? parsed : null;
        } catch (DateTimeParseException ignored) {
            // 格式错误属于可修正输入，调用方决定字段错误说明。
            return null;
        }
    }

    /**
     * 将日期显示为“星期一”至“星期日”。
     * 执行流程：取得日期对应的星期 -> 获取完整中文名称 -> 返回文本。
     *
     * @param localDate 待显示星期的日期
     * @return 完整中文星期名称
     * @throws NullPointerException 日期为空时抛出
     */
    public static String formatToChineseWeek(LocalDate localDate) {
        // 指定中文区域，避免星期文本受默认语言影响。
        return localDate.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.CHINESE);
    }

    /**
     * 将日期显示为“周一”至“周日”。
     * 执行流程：生成完整中文星期名称 -> 替换星期前缀 -> 返回文本。
     *
     * @param localDate 待显示星期的日期
     * @return 使用“周”前缀的中文星期名称
     * @throws NullPointerException 日期为空时抛出
     */
    public static String formatToChineseWeekZhou(LocalDate localDate) {
        // 保留原显示规则，仅缩短中文星期前缀。
        return formatToChineseWeek(localDate).replace("星期", "周");
    }

    /**
     * 获取业务时区当天剩余时长的秒或纳秒分量。
     * 执行流程：获取当前日期时间 -> 计算至次日零点的时长 -> 读取指定分量。
     *
     * @param unit 仅支持 SECONDS 和 NANOS，沿用 Duration.get 的分量语义
     * @return SECONDS 返回整秒数，NANOS 返回不足一秒的纳秒分量，并非总纳秒数
     * @throws NullPointerException 单位为空时抛出
     * @throws java.time.temporal.UnsupportedTemporalTypeException 单位不是秒或纳秒时抛出
     */
    public static Long getDayBalanceTime(ChronoUnit unit) {
        // 只读取一次当前时间，避免跨零点时混用两个日期。
        LocalDateTime current = now();
        // 保留旧方法的分量读取语义，使用次日零点作为当天结束边界。
        return Duration.between(current, current.plusDays(1L).with(LocalTime.MIN)).get(unit);
    }

}
