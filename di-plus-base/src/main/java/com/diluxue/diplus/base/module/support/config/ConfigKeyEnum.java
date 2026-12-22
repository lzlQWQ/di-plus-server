package com.diluxue.diplus.base.module.support.config;

import lombok.AllArgsConstructor;
import lombok.Getter;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 系统配置常量类
 *
 * @author lzl
 * @date 2026-08-19
 */
@Getter
@AllArgsConstructor
public enum ConfigKeyEnum implements BaseEnum {

    /**
     * 万能密码
     */
    SUPER_PASSWORD("super_password", "万能密码"),

    /** 统一分页策略。 */
    PAGE_SETTINGS("page_settings", "列表分页设置"),

    /**
     * 三级等保配置
     */
    LEVEL3_PROTECT_CONFIG("level3_protect_config", "三级等保配置"),
    ;

    private final String value;

    private final String desc;
}
