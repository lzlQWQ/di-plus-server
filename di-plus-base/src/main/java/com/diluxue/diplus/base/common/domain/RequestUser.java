package com.diluxue.diplus.base.common.domain;

import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;

/**
 * 当前已认证请求用户的统一身份契约。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface RequestUser {

    /**
     * 获取当前请求用户主键标识。
     *
     * @return 当前请求用户主键标识；未关联持久化账号时返回 {@code null}
     */
    Long getId();

    /**
     * 获取兼容公共调用方的当前请求用户主键标识。
     *
     * @return 当前请求用户主键标识；未关联持久化账号时返回 {@code null}
     */
    default Long getUserId() {
        return getId();
    }

    /**
     * 获取当前请求用户的展示名称。
     *
     * @return 用于审计与界面展示的用户名称快照；缺失时返回 {@code null}
     */
    String getUserName();

    /**
     * 获取当前请求用户的身份类型枚举。
     *
     * @return 用户类型枚举；未知身份时返回 {@code null}
     */
    UserTypeEnum getUserType();

    /**
     * 获取当前请求的客户端 IP 地址。
     *
     * @return 客户端 IP 地址文本；非网络请求场景允许返回 {@code null}
     */
    String getIp();

    /**
     * 获取当前请求的客户端 User-Agent 标识。
     *
     * @return 原始 User-Agent 请求头文本；缺失时返回 {@code null}
     */
    String getUserAgent();

    /**
     * 获取操作者所属部门主键标识。
     *
     * @return 所属部门主键标识；未关联部门时返回 {@code null}
     */
    default Long getDepartmentId() {
        return null;
    }

    /**
     * 获取操作者所属部门名称快照。
     *
     * @return 所属部门名称快照；未关联部门时返回 {@code null}
     */
    default String getDepartmentName() {
        return null;
    }

    /**
     * 判断当前用户是否为拥有全局数据范围的超级管理员。
     *
     * @return 超级管理员返回 {@code true}，其余身份返回 {@code false}
     */
    default Boolean getAdministratorFlag() {
        return Boolean.FALSE;
    }

}
