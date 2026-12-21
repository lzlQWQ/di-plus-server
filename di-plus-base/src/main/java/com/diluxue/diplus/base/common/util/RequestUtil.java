package com.diluxue.diplus.base.common.util;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import lombok.extern.slf4j.Slf4j;

/**
 * 请求用户工具类。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class RequestUtil {

    private static final ThreadLocal<RequestUser> REQUEST_THREAD_LOCAL = new ThreadLocal<>();

    /** 当前请求的接口入口。 */
    private static final ThreadLocal<ApiEntryEnum> INTERFACE_ENTRY = new ThreadLocal<>();

    public static void setInterfaceEntry(ApiEntryEnum entry) {
        if (entry == null) {
            INTERFACE_ENTRY.remove();
            return;
        }
        INTERFACE_ENTRY.set(entry);
    }

    public static ApiEntryEnum getInterfaceEntry() {
        return INTERFACE_ENTRY.get();
    }

    public static void setRequestUser(RequestUser requestUser) {
        if (requestUser == null) {
            REQUEST_THREAD_LOCAL.remove();
            return;
        }
        REQUEST_THREAD_LOCAL.set(requestUser);
    }

    public static RequestUser getRequestUser() {
        return REQUEST_THREAD_LOCAL.get();
    }

    public static Long getRequestUserId() {
        RequestUser requestUser = getRequestUser();
        return null == requestUser ? null : requestUser.getUserId();
    }

    public static void remove() {
        REQUEST_THREAD_LOCAL.remove();
        INTERFACE_ENTRY.remove();
    }

}
