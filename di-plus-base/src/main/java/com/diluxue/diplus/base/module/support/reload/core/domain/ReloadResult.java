package com.diluxue.diplus.base.module.support.reload.core.domain;

import lombok.Data;

/**
 * reload_result 表 实体类
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class ReloadResult {

    /**
     * 项名称
     */
    private String tag;

    /**
     * 参数
     */
    private String args;

    /**
     * 标识
     */
    private String identification;

    /**
     * 处理结果
     */
    private boolean result;

    /**
     * 异常说明
     */
    private String exception;


}
