package com.diluxue.diplus.boot.module.business.srm.profile.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.EqualsAndHashCode;
import lombok.Data;
import java.math.BigDecimal;

/**
 * 往来单位同主键的 SRM 扩展，整档停用不移除组合。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_profile", autoResultMap = true)
public class ProfileEntity extends BaseEntity {
    /** 档案主键。 */
    @TableId(type = IdType.INPUT)
    private Long id;
    /** 往来单位。 */
    private Long archiveId;
    /** 供货类型。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplyType;
    /** 加工类型。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String processType;
    /** 加工工艺。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String processCraft;
    /** 开票能力。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceAbility;
    /** 票种。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceKind;
    /** 票面税率。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal invoiceRate;
    /** 实收税点。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal actualRate;
    /** 联系网址。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String website;
    /** 营业执照。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long licenseFileId;
    /** 可开票确认截图。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long invoiceFileId;
    /** 开发说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String development;
    /** 来源流程。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceProcess;
    /** 外部标识。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String externalId;
    /** 企业税号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String enterpriseTaxNumber;
    /** 引入人。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long introducerId;
    /** 默认维护人。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerId;
    /** 是否清退。 */
    private Boolean exited;
    /** 版本。 */
    @Version
    private Integer version;
}
