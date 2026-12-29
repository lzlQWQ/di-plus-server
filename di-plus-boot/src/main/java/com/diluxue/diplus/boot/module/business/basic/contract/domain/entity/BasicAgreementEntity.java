package com.diluxue.diplus.boot.module.business.basic.contract.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 往来框架协议业务记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_agreement", autoResultMap = true)
public class BasicAgreementEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;

    /** 建档部门。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long departmentId;

    /** 协议名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 合同主体。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long partyId;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long supplierId;

    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long factoryId;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate beginDate;

    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate endDate;

    /** 协议条款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String terms;

    /** 已审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean approved;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 版本。 */
    @Version
    private Integer version;

    /** 已删除。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableLogic
    private Boolean deleted;
}
