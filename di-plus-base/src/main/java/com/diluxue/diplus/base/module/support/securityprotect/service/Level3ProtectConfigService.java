package com.diluxue.diplus.base.module.support.securityprotect.service;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.module.support.config.ConfigKeyEnum;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.securityprotect.domain.dto.Level3ProtectConfigDTO;
import com.diluxue.diplus.base.common.util.JsonUtil;
import org.springframework.stereotype.Service;

/**
 * 三级等保配置
 *
 * @author lzl
 * @date 2026-08-19
 */

@Service
@Slf4j
public class Level3ProtectConfigService {

    /**
     * 开启双因子登录，默认：开启
     * -- GETTER --
     *  开启双因子登录，默认：开启

     */
    @Getter
    private boolean twoFactorLoginEnabled = false;

    @Resource
    private JsonUtil jsonUtil;

    /**
     * 连续登录失败次数则锁定，-1表示不受限制，可以一直尝试登录
     * -- GETTER --
     *  连续登录失败次数则锁定，-1表示不受限制，可以一直尝试登录

     */
    @Getter
    private int loginFailMaxTimes = -1;

    /**
     * 连续登录失败锁定时间（单位：秒），-1表示不锁定，建议锁定30分钟
     * -- GETTER --
     *  连续登录失败锁定时间（单位：秒），-1表示不锁定，建议锁定30分钟

     */
    @Getter
    private int loginFailLockSeconds = 1800;

    /**
     * 最低活跃时间（单位：秒），超过此时间没有操作系统就会被冻结，默认-1 代表不限制，永不冻结; 默认 30分钟
     */
    private int loginActiveTimeoutSeconds = -1;

    /**
     * 密码复杂度 是否开启，默认：开启
     * -- GETTER --
     *  密码复杂度 是否开启，默认：开启

     */
    @Getter
    private boolean passwordComplexityEnabled = true;

    /**
     * 定期修改密码时间间隔（默认：天），默认：建议90天更换密码
     * -- GETTER --
     *  定期修改密码时间间隔（默认：天），默认：建议90天更换密码

     */
    @Getter
    private int regularChangePasswordDays = 90;

    /**
     * 定期修改密码不允许相同次数，默认：3次以内密码不能相同
     * -- GETTER --
     *  定期修改密码不允许相同次数，默认：3次以内密码不能相同

     */
    @Getter
    private int regularChangePasswordNotAllowRepeatTimes = 3;

    /**
     * 文件大小限制，单位 mb ，(默认：50 mb)
     * -- GETTER --
     *  文件大小限制，单位 mb ，(默认：50 mb)

     */
    @Getter
    private long maxUploadFileSizeMb = 50;

    /**
     * 文件检测，默认：不开启
     * -- GETTER --
     *  文件检测，默认：不开启

     */
    @Getter
    private boolean fileDetectFlag = false;


    @Resource
    private ConfigService configService;

    /**
     * 最低活跃时间（单位：秒），超过此时间没有操作系统就会被冻结，默认-1 代表不限制，永不冻结; 默认 30分钟
     */
    public int getLoginActiveTimeoutSeconds() {
        return loginActiveTimeoutSeconds > 0 ? loginActiveTimeoutSeconds : -1;
    }

    @PostConstruct
    void init() {
        String configValue = configService.getConfigValue(ConfigKeyEnum.LEVEL3_PROTECT_CONFIG);
        if (StrUtil.isEmpty(configValue)) {
            throw new ExceptionInInitializerError("config 表 三级等保配置为空，请进行配置！");
        }
        Level3ProtectConfigDTO level3ProtectConfigDTO = jsonUtil.fromJson(configValue, Level3ProtectConfigDTO.class);
        setProp(level3ProtectConfigDTO);
    }

    /**
     * 设置属性
     */
    private void setProp(Level3ProtectConfigDTO configDTO) {

        if (configDTO.getFileDetectFlag() != null) {
            this.fileDetectFlag = configDTO.getFileDetectFlag();
        }

        if (configDTO.getMaxUploadFileSizeMb() != null) {
            this.maxUploadFileSizeMb = configDTO.getMaxUploadFileSizeMb();
        }

        if (configDTO.getLoginFailMaxTimes() != null) {
            this.loginFailMaxTimes = configDTO.getLoginFailMaxTimes();
        }

        if (configDTO.getLoginFailLockMinutes() != null) {
            this.loginFailLockSeconds = configDTO.getLoginFailLockMinutes() * 60;
        }

        if (configDTO.getLoginActiveTimeoutMinutes() != null) {
            this.loginActiveTimeoutSeconds = configDTO.getLoginActiveTimeoutMinutes() * 60;
            this.loginActiveTimeoutSeconds = loginActiveTimeoutSeconds > 0 ? loginActiveTimeoutSeconds : -1;
        }

        if (configDTO.getPasswordComplexityEnabled() != null) {
            this.passwordComplexityEnabled = configDTO.getPasswordComplexityEnabled();
        }

        if (configDTO.getRegularChangePasswordMonths() != null) {
            this.regularChangePasswordDays = configDTO.getRegularChangePasswordMonths() * 30;
        }

        if (configDTO.getTwoFactorLoginEnabled() != null) {
            this.twoFactorLoginEnabled = configDTO.getTwoFactorLoginEnabled();
        }

        if (configDTO.getRegularChangePasswordNotAllowRepeatTimes() != null) {
            this.regularChangePasswordNotAllowRepeatTimes = configDTO.getRegularChangePasswordNotAllowRepeatTimes();
        }

        // 计算管理后台的最低活跃超时时间，未配置正数时统一设置为永不冻结
        long activeTimeout = this.loginActiveTimeoutSeconds > 0 ? getLoginActiveTimeoutSeconds() : -1;
        // 同步更新管理后台认证逻辑的最低活跃超时配置
        StpAdminUtil.getLogic().getConfigOrGlobal().setActiveTimeout(activeTimeout);
    }

    /**
     * 更新三级等保配置
     */
    public String updateLevel3Config(Level3ProtectConfigDTO configDTO) {
        // 设置属性
        setProp(configDTO);
        // 保存数据库
        String configFormJsonString = jsonUtil.toPrettyJson(configDTO);
        return configService.updateValueByKey(ConfigKeyEnum.LEVEL3_PROTECT_CONFIG, configFormJsonString);
    }
}
