package com.diluxue.diplus.boot.module.business.basic.freight.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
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
 * 分段运价持久化记录。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_freight", autoResultMap = true)
public class BasicFreightEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 运价名称。 */
    @DataChangeLogFieldLabel("运价名称")
    private String name;

    /** 供应商。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("供应商")
    private Long supplierId;

    /** 运输方式。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("运输方式")
    private Long transportId;

    /** 出发地。 */
    @DataChangeLogFieldLabel("出发地")
    private String depart;

    /** 目的地。 */
    @DataChangeLogFieldLabel("目的地")
    private String destination;

    /** 生效日期。 */
    @DataChangeLogFieldLabel("生效日期")
    private LocalDate beginDate;

    /** 截止日期。 */
    @DataChangeLogFieldLabel("截止日期")
    private LocalDate endDate;

    /** 起始数量。 */
    @DataChangeLogFieldLabel("起始数量")
    private Integer minQty;

    /** 截止数量。 */
    @DataChangeLogFieldLabel("截止数量")
    private Integer maxQty;

    /** 计价单位。 */
    @DataChangeLogFieldLabel("计价单位")
    private String unit;

    /** 单价。 */
    @DataChangeLogFieldLabel("单价")
    private BigDecimal price;

    /** 固定审核时的币种引用，原始主键不进入变更日志。 */
    @DataChangeLogFieldLabel("报价币种")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long currencyId;

    /** 运输天数。 */
    @DataChangeLogFieldLabel("运输天数")
    private Integer arrivalDays;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

    /** 已审核。 */
    @DataChangeLogFieldLabel("已审核")
    private Boolean approvedFlag;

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
