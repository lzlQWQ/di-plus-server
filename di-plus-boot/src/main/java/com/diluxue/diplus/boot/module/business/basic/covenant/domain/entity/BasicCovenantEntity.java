package com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 合同条款档案持久化记录。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_covenant", autoResultMap = true)
public class BasicCovenantEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 条款名称。 */
    @DataChangeLogFieldLabel("条款名称")
    private String name;

    /** 适用单据。 */
    @DataChangeLogFieldLabel("适用单据")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String covenantType;

    /** 付款方式。 */
    @DataChangeLogFieldLabel("付款方式")
    private String payType;

    /** 默认条款。 */
    @DataChangeLogFieldLabel("默认条款")
    private Boolean defaultFlag;

    /** 条款正文。 */
    @DataChangeLogFieldLabel("条款正文")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String covenant;

    /** 繁体正文。 */
    @DataChangeLogFieldLabel("繁体正文")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String covenantTw;

    /** 英文正文。 */
    @DataChangeLogFieldLabel("英文正文")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String covenantEn;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
