package com.diluxue.diplus.base.module.support.securityprotect.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @author lzl
 * @description:
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName("password_log")
public class PasswordLogEntity extends BaseEntity {

    /**
     * 主键id
     */
    @TableId
    @SerializeAsString
    private Long id;

    private Integer userType;

    @SerializeAsString

    private Long userId;

    private String oldPassword;

    private String newPassword;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;

    /**
     * 更新时间
     */

    /**
     * 创建时间
     */

}
