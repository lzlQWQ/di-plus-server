package com.diluxue.diplus.boot.module.system.user.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import org.springframework.dao.DuplicateKeyException;

/**
 * 数据库账号占用索引的稳定业务翻译。
 *
 * @author lzl
 * @since 2026/12/18
 */
public final class AccountIdentityConflict {

    private AccountIdentityConflict() {
    }

    public static BusinessException translate(DuplicateKeyException failure) {
        String detail = failure.getMostSpecificCause().getMessage();
        if (detail != null && detail.contains("uk_user_phone")) {
            return new BusinessException(UserErrorCode.ALREADY_EXIST, "手机号已存在");
        }
        if (detail != null && detail.contains("uk_user_username")) {
            return new BusinessException(UserErrorCode.ALREADY_EXIST, "登录名重复");
        }
        return new BusinessException(UserErrorCode.ALREADY_EXIST, "账号标识已被占用");
    }
}
