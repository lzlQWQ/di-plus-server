package com.diluxue.diplus.boot.module.business.automation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 公司共享的单行策略。固定主键由安装脚本创建，不提供创建和删除动作。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("business_automation")
public class AutomationEntity extends BaseEntity {
    /** 部署库内唯一配置标识。 */
    @TableId(type = IdType.INPUT)
    private Long id;

    /** 稳定策略编码和字符串值的映射。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String settings;

    /** 编辑版本，条件更新成功后递增。 */
    private Integer version;
}
