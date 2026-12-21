package com.diluxue.diplus.base.common.auth;

import cn.dev33.satoken.stp.StpLogic;

/**
 * 固定管理域认证入口。 @author Codex @since 2026/10/21
 */
public final class StpAdminUtil {
    /**
     * 进程内唯一的 admin 认证实例，不按请求变更类型。
     */
    private static final StpLogic LOGIC = new StpLogic("admin");

    /**
     * 取得固定实例。执行流程：返回已注册的域实例。 @return 固定域逻辑
     */
    public static StpLogic getLogic() {
        return LOGIC;
    }
}
