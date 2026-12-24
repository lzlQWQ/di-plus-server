package com.diluxue.diplus.boot.module.business.customer.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 客户档案两级审核状态枚举。
 *
 * <p>同时表达业务审核状态（{@code check_state}）与财务审核状态（{@code finance_state}）的持久化二值编码（0 未审、1 已审），
 * 以及面向列表筛选的组合审核阶段编码（0 未审核、1 已业务审核、2 已财务审核）。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Getter
@AllArgsConstructor
public enum CustomerAuditStateEnum implements BaseEnum {

    /** 未审核状态（业务未审或财务未审）。 */
    UNCHECKED(0, "未审核"),

    /** 已审核状态（已业务审核或已财务审核）。 */
    CHECKED(1, "已审核");

    /** 列表组合筛选码：未审核（check_state = 0）。 */
    public static final int FILTER_UNCHECKED = 0;

    /** 列表组合筛选码：已业务审核未财审（check_state = 1 且 finance_state = 0）。 */
    public static final int FILTER_CHECKED_ONLY = 1;

    /** 列表组合筛选码：已财务审核（check_state = 1 且 finance_state = 1）。 */
    public static final int FILTER_FINANCE_CHECKED = 2;

    /** 审核状态持久化编码。 */
    private final Integer value;

    /** 审核状态中文描述。 */
    private final String desc;

    /**
     * 按持久化编码查找审核状态枚举。
     *
     * <p>执行流程：步骤一 -> 遍历枚举项并比对持久化编码 -> 步骤二 -> 命中返回枚举项，否则返回 null。</p>
     *
     * @param value 审核状态编码
     * @return 匹配的枚举项，未匹配返回 {@code null}
     */
    public static CustomerAuditStateEnum fromValue(Integer value) {
        for (CustomerAuditStateEnum item : values()) {
            if (Objects.equals(item.value, value)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 将业务审核状态编码转换为中文展示文字。
     *
     * <p>执行流程：步骤一 -> 按编码匹配枚举项 -> 步骤二 -> 返回业务审核中文文案。</p>
     *
     * @param value 业务审核状态编码
     * @return 业务审核中文文案
     */
    public static String describeCheck(Integer value) {
        // 已审核明确标注为“已业务审核”，其余返回“未审核”
        return Objects.equals(CHECKED.value, value) ? "已业务审核" : UNCHECKED.desc;
    }

    /**
     * 将财务审核状态编码转换为中文展示文字。
     *
     * <p>执行流程：步骤一 -> 按编码匹配枚举项 -> 步骤二 -> 返回财务审核中文文案。</p>
     *
     * @param value 财务审核状态编码
     * @return 财务审核中文文案
     */
    public static String describeFinance(Integer value) {
        // 已财审明确标注为“已财务审核”，其余返回“未财审”
        return Objects.equals(CHECKED.value, value) ? "已财务审核" : "未财审";
    }
}
