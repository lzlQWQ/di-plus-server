package com.diluxue.diplus.base.common.util;

import java.util.regex.Pattern;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.util.Locale;
import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import lombok.extern.slf4j.Slf4j;

/**
 * 验证工具类
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class VerificationUtil {

    /**
     * 手机号码验证规则
     */
    public static final String PHONE_REGEXP = "^1[3-9][0-9]{9}$";

    /**
     * 固定号码验证规则
     */
    public static final String FIXED_PHONE_REGEXP = "^0\\d{2,3}-[1-9]\\d{6,7}$";

    /**
     * 密码正则校验
     */
    public static final String PWD_REGEXP = "^[A-Za-z0-9.]{6,15}$";

    /**
     * 车牌号
     */
    public static final String CAR_NUMBER =
            "([京津沪渝冀豫云辽黑湘皖鲁新苏浙赣鄂桂甘晋蒙陕吉闽贵粤青藏川宁琼]{1}(([A-HJ-Z]{1}[A-HJ-NP-Z0-9]{5})|([A-HJ-Z]{1}(([DF]{1}[A-HJ-NP-Z0-9]{1}[0-9]{4})|([0-9]{5}[DF]{1})))|" + "([A-HJ-Z" + "]{1}[A-D0-9]{1}[0-9]{3}警)))|" +
                    "([0-9]{6}使)|((([沪粤川云桂鄂陕蒙藏黑辽渝]{1}A)|鲁B|闽D|蒙E|蒙H)[0-9]{4}领)|(WJ[京津沪渝冀豫云辽黑湘皖鲁新苏浙赣鄂桂甘晋蒙陕吉闽贵粤青藏川宁琼·•]{1}[0-9]{4}[TDSHBXJ0-9]{1})|" + "([VKHBSLJNGCE]{1}[A-DJ-PR" + "-TVY]{1}[0-9]{5})";

    /**
     * 日期年月日校验 yyyy-MM-dd HH:mm:ss
     */
    public static final String DATE_TIME = "^((([0-9]{3}[1-9]|[0-9]{2}[1-9][0-9]{1}|[0-9]{1}[1-9][0-9]{2}|[1-9][0-9]{3})-(((0[13578]|1[02])-(0[1-9]|[12][0-9]|3[01]))|((0[469]|11)-(0[1-9" +
            "]|[12][0-9]|30))|(02-(0[1-9]|[1][0-9]|2[0-8]))))|((([0-9]{2})(0[48]|[2468][048]|[13579][26])|((0[48]|[2468][048]|[3579][26])00))-02-29))\\s+([0-1]?[0-9]|2[0-3]):([0-5][0-9]):([0-5][0-9])$";

    /**
     * 日期校验 yyyy-MM-dd
     */
    public static final String DATE = "(([0-9]{3}[1-9]|[0-9]{2}[1-9][0-9]{1}|[0-9]{1}[1-9][0-9]{2}|[1-9][0-9]{3})-(((0[13578]|1[02])-(0[1-9]|[12][0-9]|3[01]))|((0[469]|11)-(0[1-9]|[12][0-9]|30))"
            + "|(02-(0[1-9]|[1][0-9]|2[0-8])))|((([0-9]{2})(0[48]|[2468][048]|[13579][26])|((0[48]|[2468][048]|[3579][26])00))-02-29)" + "([0-9]{3}[1-9]|[0-9]{2}[1-9][0-9]{1}|[0-9]{1}[1-9][0-9]{2}|[1-9"
            + "][0-9]{3})-(((0[13578]|1[02])-(0[1-9]|[12][0-9]|3[01]))|((0[469]|11)-(0[1-9]|[12][0-9]|30))|(02-(0[1-9]|[1][0-9]|2[0-8]))))|(" + "(([0-9]{2})(0[48]|[2468][048]|[13579][26])|(" + "(0[48" + "]|[2468][048]|[3579][26])00))-02-29)";

    public static final String DATE_TIME_HM = "^((([0-9]{3}[1-9]|[0-9]{2}[1-9][0-9]{1}|[0-9]{1}[1-9][0-9]{2}|[1-9][0-9]{3})-(((0[13578]|1[02])-(0[1-9]|[12][0-9]|3[01]))|((0[469]|11)-(0[1-9]|[12][0-9]|30))|(02-(0[1-9]|[1][0-9]|2[0-8]))))|((([0-9]{2})(0[48]|[2468][048]|[13579][26])|((0[48]|[2468][048]|[3579][26])00))-02-29))\\s+([0-1]?[0-9]|2[0-3]):([0-5][0-9])$";

    /**
     * 年月校验 例: 2019-10
     */
    public static final String YEAR_MONTH = "^\\d{4}-((0([1-9]))|(1(0|1|2)))$";

    /**
     * 时间区间验证 10:23-19:00
     */
    public static final String TIME_SECTION = "^(0[0-9]|1[0-9]|2[0-3]):(0[0-9]|[1-5][0-9])-(0[0-9]|1[0-9]|2[0-3]):(0[0-9]|[1-5][0-9])$";

    /**
     * 时间验证 10:23
     */
    public static final String TIME = "^(0[0-9]|1[0-9]|2[0-3]):(0[0-9]|[1-5][0-9])$";

/**
     * URL
     */
    public static final String URL = "[a-zA-z]+://[^\\s]*";

    /**
     * 邮箱
     */
    public static final String EMAIL = "[\\w!#$%&'*+/=?^_`{|}~-]+(?:\\.[\\w!#$%&'*+/=?^_`{|}~-]+)*@(?:[\\w](?:[\\w-]*[\\w])?\\.)+[\\w](?:[\\w-]*[\\w])?";

    /**
     * 整数
     */
    public static final String INTEGER = "^-?[1-9]\\d*$";

    /**
     * 小数
     */
    public static final String DOUBLE = "^-?[1-9]\\d*\\.\\d*|0\\.\\d*[1-9]\\d*$";



    /** 手机号统一格式错误提示，不包含输入原文。 */
    public static final String PHONE_MESSAGE = "请输入正确的11位手机号";
    /** 身份证统一格式错误提示，不包含输入原文。 */
    public static final String ID_CARD_MESSAGE = "请输入有效的18位身份证号";
    /** 身份证结构：地址首位非零、十七位数字及末位校验字符。 */
    private static final String ID_CARD_STRUCTURE = "^[1-9][0-9]{16}[0-9X]$";
    /** 前十七位的标准校验权重，顺序不可调整。 */
    private static final int[] ID_CARD_WEIGHTS = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
    /** 加权和模十一对应的末位字符。 */
    private static final String ID_CARD_CHECK_CODES = "10X98765432";
    /** 与 ECMAScript trim 完全一致的首尾空白集合。 */
    private static final Pattern EDGE_WHITESPACE = Pattern.compile("^[\\x{0009}-\\x{000D}\\x{0020}\\x{00A0}\\x{1680}\\x{2000}-\\x{200A}\\x{2028}\\x{2029}\\x{202F}\\x{205F}\\x{3000}\\x{FEFF}]+|[\\x{0009}-\\x{000D}\\x{0020}\\x{00A0}\\x{1680}\\x{2000}-\\x{200A}\\x{2028}\\x{2029}\\x{202F}\\x{205F}\\x{3000}\\x{FEFF}]+$");

    /**
     * 标准化手机号。执行流程：空值原样返回；非空时删除约定首尾空白。
     * @param value 原始号码
     * @return 标准化号码，保留 null
     */
    public static String normalizePhone(String value) {
        // 只删除边缘空白，内部空白留给格式检查拒绝。
        return value == null ? null : EDGE_WHITESPACE.matcher(value).replaceAll("");
    }

    /**
     * 标准化身份证。执行流程：统一去首尾空白 -> 非空时将校验字符转大写。
     * @param value 原始证件号码
     * @return 标准化证件号码，保留 null
     */
    public static String normalizeIdCard(String value) {
        // 复用与前端相同的空白处理，避免查重与保存使用不同值。
        String normalized = normalizePhone(value);
        // 固定语言环境，避免运行机器语言影响大小写。
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    /**
     * 判断非空手机号是否合法。执行流程：标准化 -> 匹配公共正则，空值返回 false。
     * @param value 原始号码
     * @return 是否合法
     */
    public static boolean isPhone(String value) {
        // 用标准化号码统一前端与后端接受范围。
        String normalized = normalizePhone(value);
        // 空值必填语义由调用方独立决定。
        return normalized != null && normalized.matches(PHONE_REGEXP);
    }

    /**
     * 写入前校验必填手机号。执行流程：标准化 -> 非法时记录安全日志并抛错 -> 返回合法号码。
     * @param value 原始号码
     * @return 标准化合法号码
     * @throws BusinessException 号码缺失或格式非法
     */
    public static String requirePhone(String value) {
        // 不对内部开户验证整个管理员 DTO，避免其邮箱约束影响内部调用。
        String normalized = normalizePhone(value);
        // 格式检查同时拒绝空串和 null。
        if (!isPhone(normalized)) {
            // 构造统一参数异常，日志只保留规则名称与安全异常。
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, PHONE_MESSAGE);
            // 不输出号码及派生生日。
            log.error("#号码校验 - #手机号格式拒绝, #规则: {}", "PHONE_V1", exception);
            throw exception;
        }
        return normalized;
    }

    /**
     * 解析当前业务日期下的身份证。执行流程：取得北京时间日期 -> 委托确定性解析。
     * @param value 原始证件号码
     * @return 合法身份信息；非法返回 null
     */
    public static IdentityInfo parseIdCard(String value) {
        // 当前日期统一由系统业务时区提供。
        return parseIdCard(value, DateUtil.today());
    }

    /**
     * 严格解析身份证。执行流程：标准化和结构检查 -> 校验末位 -> 检查真实生日与未来日期 -> 计算性别和周岁。
     * 任一校验不通过返回 null，不抛出格式解析异常。
     * @param value 原始证件号码
     * @param today 明确的业务日期，测试可固定
     * @return 身份信息；非法返回 null
     */
    public static IdentityInfo parseIdCard(String value, LocalDate today) {
        // 标准化后的值用于结构检查及最终持久化。
        String normalized = normalizeIdCard(value);
        // 地址首位不能为零，生日年限由四位数字与下方日期检查共同限制。
        if (normalized == null || today == null || !normalized.matches(ID_CARD_STRUCTURE)) {
            return null;
        }
        // 加权和用于选取标准末位校验字符。
        int checksum = 0;
        // 遍历上限由十七个标准权重决定，不包含末位本身。
        for (int index = 0; index < ID_CARD_WEIGHTS.length; index++) {
            // ASCII 结构检查已通过，此处直接转换为十进制数位。
            checksum += (normalized.charAt(index) - '0') * ID_CARD_WEIGHTS[index];
        }
        // 核对校验位，非法号码不能用于身份派生。
        if (ID_CARD_CHECK_CODES.charAt(checksum % ID_CARD_CHECK_CODES.length()) != normalized.charAt(17)) {
            return null;
        }
        try {
            // 直接按身份证固定段构造真实年月日，拒绝宽松日期纠正。
            LocalDate birthDate = LocalDate.of(Integer.parseInt(normalized.substring(6, 10)),
                    Integer.parseInt(normalized.substring(10, 12)), Integer.parseInt(normalized.substring(12, 14)));
            // LocalDate 支持零年，但身份证契约不允许零年或未来生日。
            if (birthDate.getYear() < 1 || birthDate.isAfter(today)) {
                return null;
            }
            // 周岁先计算年份差，生日尚未到时减一；闰日按月日比较在三月一日增岁。
            int age = today.getYear() - birthDate.getYear();
            // 比较月日而非 plusYears，避免将闰日自动调整至二月末。
            if (today.getMonthValue() < birthDate.getMonthValue()
                    || (today.getMonthValue() == birthDate.getMonthValue() && today.getDayOfMonth() < birthDate.getDayOfMonth())) {
                age--;
            }
            // 顺序码奇数对应男，偶数对应女，复用系统性别枚举。
            int gender = (normalized.charAt(16) - '0') % 2 == 1
                    ? GenderEnum.MAN.getValue() : GenderEnum.WOMAN.getValue();
            // 返回不可变身份快照，供业务层覆盖不可信派生字段。
            return new IdentityInfo(normalized, birthDate, gender, age);
        } catch (DateTimeException exception) {
            // 无效日历日期是预期校验失败，由写入口统一记录安全错误。
            return null;
        }
    }

    /**
     * 写入前校验必填身份证。执行流程：解析身份 -> 失败记录安全日志并抛错 -> 返回身份快照。
     * @param value 原始证件号码
     * @return 合法身份信息
     * @throws BusinessException 身份证缺失或非法
     */
    public static IdentityInfo requireIdCard(String value) {
        // 单次解析同时完成标准化、格式、生日与校验位检查。
        IdentityInfo identity = parseIdCard(value);
        if (identity == null) {
            // 构造统一参数异常，日志只保留规则名称与安全异常。
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, ID_CARD_MESSAGE);
            // 不输出号码及派生生日。
            log.error("#号码校验 - #身份证格式拒绝, #规则: {}", "ID_CARD_V1", exception);
            throw exception;
        }
        return identity;
    }

    /**
     * 校验通过后的不可变身份快照。
     * @param idCard 标准化的证件号码
     * @param birthDate 严格验证的出生日期
     * @param gender 系统性别枚举值
     * @param age 指定业务日期下已满周岁
     */
    public record IdentityInfo(String idCard, LocalDate birthDate, int gender, int age) {
    }
}
