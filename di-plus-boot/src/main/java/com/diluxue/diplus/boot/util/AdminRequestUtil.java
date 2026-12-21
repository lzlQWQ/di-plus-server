package com.diluxue.diplus.boot.util;

import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;

/**
 * admin 端的请求工具类
 *
 * @author lzl
 * @date 2026-08-19
 */
public final class AdminRequestUtil {


    public static AdminRequestUser getRequestUser() {
        return (AdminRequestUser) RequestUtil.getRequestUser();
    }

    public static Long getRequestUserId() {
        RequestUser requestUser = getRequestUser();
        return null == requestUser ? null : requestUser.getUserId();
    }


}
