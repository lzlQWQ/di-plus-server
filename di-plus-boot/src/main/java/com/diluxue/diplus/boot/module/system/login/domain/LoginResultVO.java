package com.diluxue.diplus.boot.module.system.login.domain;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 登录结果信息视图对象。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LoginResultVO extends AdminRequestUser {

    /**
     * 会话访问令牌。
     */
    @Schema(description = "token")
    private String token;

    /**
     * 会话令牌剩余有效期，单位为秒。
     */
    @Schema(description = "token 剩余有效期，单位：秒")
    private Long expiresIn;

    /** 当前登录快照采用的 Redis 代次，仅用于客户端比对变化，不用于鉴权。 */
    @Schema(description = "当前有效权限版本")
    private String permissionVersion;

    /**
     * 当前授权菜单列表。
     */
    @Schema(description = "菜单列表")
    private List<MenuVO> menuList;

    /**
     * 当前生效的字段查看与修改授权列表，无字段授权时返回空列表。
     */
    @Schema(description = "字段权限列表")
    private List<UserPermission.FieldGrant> fieldPermissions;

    /**
     * 是否需要修改密码标识。
     */
    @Schema(description = "是否需要修改密码")
    private Boolean needUpdatePwdFlag;

    /**
     * 上次成功登录 IP 地址。
     */
    @Schema(description = "上次登录ip")
    private String lastLoginIp;

    /**
     * 上次成功登录 IP 归属地区。
     */
    @Schema(description = "上次登录ip地区")
    private String lastLoginIpRegion;

    /**
     * 上次成功登录客户端标识。
     */
    @Schema(description = "上次登录user-agent")
    private String lastLoginUserAgent;

    /**
     * 上次成功登录时间。
     */
    @Schema(description = "上次登录时间")
    private LocalDateTime lastLoginTime;
}
