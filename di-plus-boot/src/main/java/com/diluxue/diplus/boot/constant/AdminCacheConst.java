package com.diluxue.diplus.boot.constant;

import com.diluxue.diplus.base.constant.CacheKeyConst;

/**
 * 管理端缓存键常量定义。
 *
 * @author lzl
 * @since 2026-08-19
 */
public class AdminCacheConst extends CacheKeyConst {

    /**
     * 登录会话与权限缓存键定义。
     */
    public static class Login {

        /**
         * 请求用户登录身份缓存名称，内部键形态为 {@code admin:{id}:{generation}}。
         */
        public static final String REQUEST_USER = "login-user";

        /**
         * 请求用户权限集合缓存名称，内部键形态为 {@code admin:{id}:{generation}}。
         */
        public static final String USER_PERMISSION = "user-permission";

        /**
         * 管理端登录与权限缓存内部键前缀，与账号主键和缓存代次按冒号拼接为 {@code admin:{id}:{generation}}。
         */
        public static final String ADMIN_KEY_PREFIX = "admin:";
    }
}
