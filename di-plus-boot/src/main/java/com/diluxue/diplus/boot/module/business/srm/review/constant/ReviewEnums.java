package com.diluxue.diplus.boot.module.business.srm.review.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 任务与发布规则的稳定编码。
 * @author Codex
 * @since 2026/12/29
 */
public interface ReviewEnums {

    /** 首评与周期评估。 */
    @Getter
    @RequiredArgsConstructor
    enum Kind implements BaseEnum {
        /** 首次评估。 */
        FIRST("首次评估"),
        /** 周期评估。 */
        PERIOD("周期评估");

        /** 业务中文含义。 */
        private final String desc;

        /** 读取枚举名 -> 返回数据库编码。 */
        @Override
        public String getValue() {
            // 使用固定英文名与同域事件交互。
            return name();
        }
    }

    /** 任务生命周期。 */
    @Getter
    @RequiredArgsConstructor
    enum Status implements BaseEnum {
        /** 待评分。 */
        PENDING("待评分"),
        /** 评分已批准。 */
        APPROVED("评分已批准"),
        /** 保持原评分。 */
        KEPT("保持原评分"),
        /** 冻结。 */
        FROZEN("冻结"),
        /** 终止。 */
        CANCELLED("终止");

        /** 业务中文含义。 */
        private final String desc;

        /** 读取枚举名 -> 返回数据库编码。 */
        @Override
        public String getValue() {
            // 使用固定英文名与同域事件交互。
            return name();
        }
    }

    /** 互斥计时方式。 */
    @Getter
    @RequiredArgsConstructor
    enum Mode implements BaseEnum {
        /** 自然半年。 */
        HALF_YEAR("自然半年"),
        /** 满180天。 */
        DAYS_180("满180天");

        /** 业务中文含义。 */
        private final String desc;

        /** 读取枚举名 -> 返回数据库编码。 */
        @Override
        public String getValue() {
            // 使用固定英文名与同域事件交互。
            return name();
        }
    }
}
