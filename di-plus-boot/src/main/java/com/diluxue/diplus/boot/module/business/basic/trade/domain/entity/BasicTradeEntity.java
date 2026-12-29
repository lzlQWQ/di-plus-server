package com.diluxue.diplus.boot.module.business.basic.trade.domain.entity;

import java.math.BigDecimal;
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
 * 港口与进出口费用持久化记录。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_trade", autoResultMap = true)
public class BasicTradeEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 项目名称。 */
    @DataChangeLogFieldLabel("项目名称")
    private String name;

    /** 项目类别。 */
    @DataChangeLogFieldLabel("项目类别")
    private String tradeKind;

    /** 上级项目。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("上级项目")
    private Long parentId;

    /** 运输方式。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("运输方式")
    private Long transportId;

    /** 费用单价。 */
    @DataChangeLogFieldLabel("费用单价")
    private BigDecimal price;

    /** 计价单位。 */
    @DataChangeLogFieldLabel("计价单位")
    private String unit;

    /** 英文名称。 */
    @DataChangeLogFieldLabel("英文名称")
    private String nameEn;

    /** 同级顺序。 */
    @DataChangeLogFieldLabel("同级顺序")
    private Integer sortOrder;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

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
