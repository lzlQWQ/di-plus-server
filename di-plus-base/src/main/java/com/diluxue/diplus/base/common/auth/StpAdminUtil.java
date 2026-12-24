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
        if (RequestUtil.getOpenAccount() == null) return getLogic().hasPermission(code);
        var permissions = RequestUtil.getUserPermission();
        return permissions != null && permissions.getPermissionList().contains(code);
    }

    /** 网页请求保留原鉴权异常；应用导入每行还须复核实际动作的双方授权。 */
    public static void checkPermission(String code) {
        // 网页增量导入沿用管理会话的动作权限检查。
        if (RequestUtil.getOpenAccount() == null) {
            getLogic().checkPermission(code);
            return;
        }
        // 开放接口没有网页令牌，权限来自绑定时的应用与代办人交集。
        if (!hasPermission(code)) {
            throw new com.diluxue.diplus.base.common.exception.BusinessException(
                    com.diluxue.diplus.base.common.code.UserErrorCode.NO_PERMISSION);
        }
    }

    private static final StpLogic LOGIC = new StpLogic("admin");

    /**
     * 取得固定实例。执行流程：返回已注册的域实例。 @return 固定域逻辑
     */
    public static StpLogic getLogic() {
        return LOGIC;
    }
}
