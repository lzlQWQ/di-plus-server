package com.diluxue.diplus.base.module.support.securityprotect.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 登录失败记录
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@SuperBuilder
@TableName("login_fail")
@AllArgsConstructor
@NoArgsConstructor
public class LoginFailEntity extends BaseEntity {


    /** 登录失败记录主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 用户id
     */
    @SerializeAsString
    private Long userId;

    /**
     * 用户类型
     */
    private Integer userType;

    /**
     * 登录名
     */
    private String username;

    /**
     * 锁定状态
     */
    private Boolean lockFlag;

    /**
     * 登录失败次数
     */
    private Integer loginFailCount;

    /**
     * 连续登录失败锁定开始时间
     */
    private LocalDateTime loginLockBeginTime;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;





}
