package com.diluxue.diplus.boot.module.business.srm.rules.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmCenterBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmSwitchBO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 按版本追加的公司配置。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_settings", autoResultMap = true)
public class SrmSettingsEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;

    /** 乐观锁版本。 */
    @Version
    private Integer version;

    /** 组织与周期。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private SrmCenterBO centers;

    /** 启停配置。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private SrmSwitchBO switches;

    /** 审批依据或停用原因。 */
    private String reason;
}
