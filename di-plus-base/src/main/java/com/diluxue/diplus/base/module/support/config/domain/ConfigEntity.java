package com.diluxue.diplus.base.module.support.config.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.ToString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;

import java.time.LocalDateTime;

/**
 * 系统配置参数 实体类
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName("config")
public class ConfigEntity extends BaseEntity {

    /** 系统配置参数主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 参数key
     */
    private String configKey;

    /**
     * 参数的值
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @ToString.Exclude
    private String configValue;

    /**
     * 参数名称
     */
    private String configName;

    /**
     * 备注
     */
    private String remark;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;


}
