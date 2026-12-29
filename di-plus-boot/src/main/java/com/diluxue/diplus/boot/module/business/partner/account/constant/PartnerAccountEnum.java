package com.diluxue.diplus.boot.module.business.partner.account.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 往来单位收款账户业务枚举与状态常量。
 *
 * <p>账户性质沿用生产页面定义：1 表示私账，2 表示公账；
 * 同时集中维护账户启停状态（0 停用、1 启用）与外部同步标志（0 本地维护、1 外部同步）持久化编码。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Getter
@AllArgsConstructor
public enum PartnerAccountEnum implements BaseEnum {

    /** 私账（个人收款账户），映射 {@code partner_account.account_type = 1}。 */
    PRIVATE_ACCOUNT(PartnerAccountEnum.ACCOUNT_TYPE_PRIVATE, "私账"),

    /** 公账（对公收款账户），映射 {@code partner_account.account_type = 2}。 */
    PUBLIC_ACCOUNT(PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC, "公账");

    /** 账户性质持久化编码：私账。 */
    public static final int ACCOUNT_TYPE_PRIVATE = 1;

    /** 账户性质持久化编码：公账。 */
    public static final int ACCOUNT_TYPE_PUBLIC = 2;

    /** 账户状态持久化编码：停用（新建默认状态）。 */
    public static final int STATUS_DISABLED = 0;

    /** 账户状态持久化编码：启用。 */
    public static final int STATUS_ENABLED = 1;

    /** 外部同步标志持久化编码：本地维护。 */
    public static final int EXTERNAL_SYNC_LOCAL = 0;

    /** 外部同步标志持久化编码：外部同步（禁止直接编辑、删除或启停）。 */
    public static final int EXTERNAL_SYNC_REMOTE = 1;

    /** 账户性质持久化编码，1 表示私账，2 表示公账。 */
    private final Integer value;

    /** 账户性质中文描述。 */
    private final String desc;

    /**
     * 按持久化编码解析账户性质枚举。
     *
     * <p>执行流程：步骤一 -> 编码为空时直接返回 null ->
     * 步骤二 -> 遍历枚举项精确匹配编码 -> 命中则返回对应枚举，否则返回 null。</p>
     *
     * @param value 数据库存储的账户性质编码
     * @return 匹配的账户性质枚举；非法编码返回 {@code null}
     */
    public static PartnerAccountEnum fromValue(Integer value) {
        if (value == null) {
            return null;
        }
        // 遍历已定义账户性质枚举项进行精确值匹配
        for (PartnerAccountEnum item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 判断给定整数是否为合法的收款账户启停状态编码（0 停用或 1 启用）。
     *
     * <p>执行流程：步骤一 -> 比较编码是否等于停用或启用常量并返回布尔结果。</p>
     *
     * @param status 待校验状态编码
     * @return 合法返回 {@code true}，否则返回 {@code false}
     */
    public static boolean isValidStatus(Integer status) {
        return status != null && (status == STATUS_DISABLED || status == STATUS_ENABLED);
    }

    /** 收款账户票种，空值为未登记。 */
    @Getter
    @AllArgsConstructor
    public enum Invoice implements BaseEnum {
        SPECIAL("SPECIAL", "专票"),
        NORMAL("NORMAL", "普票"),
        NONE("NONE", "无");

        /** 与票种选项一致的持久化值。 */
        private final String value;
        /** 用于票种展示的中文名称。 */
        private final String desc;

        /** 未登记保留为空 -> 非空仅接受已知票种。 */
        public static boolean accepts(String code) {
            // 严格匹配登记编码，防止无效值写入账户。
            return code == null || SPECIAL.equalsValue(code) || NORMAL.equalsValue(code) || NONE.equalsValue(code);
        }
    }
}
