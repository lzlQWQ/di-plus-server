package com.diluxue.diplus.boot.module.business.cooperation.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO;
import lombok.Getter;
import lombok.Setter;

/**
 * 外协及物料加工已审调整。申请提交后只允许审批状态变化。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName(value = "cooperation_adjustment", autoResultMap = true)
public class CooperationAdjustment extends BaseEntity {
    /** 申请主键。 */
    @TableId
    public Long id;
    /** 记录范围从原加工单继承。 */
    public Long documentId;
    /** 提交申请后加工单的乐观锁版本。 */
    public Integer documentVersion;
    /** 单向审批状态。 */
    public String status;
    /** 申请原因仅在授权历史中展示。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String reason;
    /** 前后值来自已锁定的单据，禁止客户端直接指定。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class)
    public CooperationAdjustmentBO adjustmentData;
    /** 调整状态更新版本。 */
    @Version
    public Integer version;
}
