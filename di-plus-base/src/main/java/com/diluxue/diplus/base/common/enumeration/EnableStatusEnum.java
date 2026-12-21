package com.diluxue.diplus.base.common.enumeration;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 通用启用状态，供各业务模块共用。
 *
 * @author Codex
 * @since 2026/11/02
 */
@Getter
@AllArgsConstructor
public enum EnableStatusEnum implements BaseEnum {

    /**
     * 启用，可按所属业务规则使用。
     */
    ENABLED(1, "启用"),

    /**
     * 禁用，保留记录，由所属业务限制使用。
     */
    DISABLED(0, "禁用");

    /**
     * 数据库存储和接口传输的状态编码：1 为启用，0 为禁用。
     */
    private final Integer value;

    /**
     * 页面和接口文档使用的状态名称。
     */
    private final String desc;
}
