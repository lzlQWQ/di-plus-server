package com.diluxue.diplus.base.common.auth;

import com.diluxue.diplus.base.common.util.RequestUtil;
import cn.dev33.satoken.stp.StpLogic;

/**
 * 固定管理域认证入口。 @author Codex @since 2026/10/21
 */
public final class StpAdminUtil {
    /**
     * 应用调用复用请求内的权限交集，网页会话沿用 Sa-Token。
     */
    public static boolean hasPermission(String code) {
        if (RequestUtil.getOpenAccount() == null) return LOGIC.hasPermission(code);
        var permissions = RequestUtil.getUserPermission();
        return permissions != null && permissions.getPermissionList().contains(code);
    }

    private static final StpLogic LOGIC = new StpLogic("admin");

    /**
     * 取得固定实例。执行流程：返回已注册的域实例。 @return 固定域逻辑
     */
    public static StpLogic getLogic() {
        return LOGIC;
    }
}
