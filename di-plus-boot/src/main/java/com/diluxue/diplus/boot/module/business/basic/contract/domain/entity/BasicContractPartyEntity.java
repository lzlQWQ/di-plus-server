package com.diluxue.diplus.boot.module.business.basic.contract.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 合同主体业务记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_contract_party", autoResultMap = true)
public class BasicContractPartyEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;

    /** 所属公司。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long companyId;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String shortName;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameEn;

    /** 繁体名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameTw;

    /** 越南语名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameVi;

    /** 日文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameJa;

    /** 法定代表人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String legalRepresentative;

    /** 公司地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String companyAddress;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String linkTel;

    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 共享公司。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> sharedIds;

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
