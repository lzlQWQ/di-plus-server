package com.diluxue.diplus.base.module.support.reload.core.domain;

import lombok.Data;

/**
 * reload项目
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class ReloadItem {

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

}
