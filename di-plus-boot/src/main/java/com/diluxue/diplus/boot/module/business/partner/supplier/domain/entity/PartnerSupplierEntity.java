package com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 往来单位供应商扩展资料持久化实体，映射 {@code partner_supplier} 表。
 *
 * <p>与 {@code partner_archive} 共用同一主键（{@link IdType#INPUT}）；本期仅映射标准页开放列，
 * 不声明跟单人、凭证科目及自定义备用 4–15/数字/日期列，避免写入操作覆盖存量或后置列。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_supplier", autoResultMap = true)
public class PartnerSupplierEntity extends BaseEntity {

    /** 主键 ID，直接复用所属 {@code partner_archive.id}。 */
    @TableId(type = IdType.INPUT)
    @SerializeAsString
    private Long id;

    /**
     * 供应商类型编码：1 面料、2 辅料、3 全部。
     *
     * @see PartnerSupplierEnum
     */
    private Integer supplierType;

    /** 供应商分类字典值，对应字典 {@code partner_supplier_category}。 */
    private String supplierCategory;

    /** 档案排序号，默认按编码后以此字段升序排列。 */
    private Integer sortOrder;

    /** 英文名。 */
    private String nameEn;

    /** 繁体中文名。 */
    private String nameTw;

    /** 越南语名。 */
    private String nameVi;

    /** 日文名。 */
    private String nameJa;

    /** 购置期（天数，保留两位小数）。 */
    private BigDecimal purchasePeriod;

    /** 交货方式，对应字典 {@code partner_delivery_type}。 */
    private String deliveryType;

    /** 交货周期文本。 */
    private String deliveryCycle;

    /** 起订量文本。 */
    private String minimumOrderQuantity;

    /** 产地文本。 */
    private String placeOrigin;

    /**
     * 指定供应商开关标志：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isSpecified;

    /**
     * 供应商条码绑定开关标志：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isProviderBarcode;

    /**
     * 条码绑定方向编码：1 入库、2 出库。
     *
     * @see PartnerSupplierEnum#BIND_TYPE_INBOUND
     * @see PartnerSupplierEnum#BIND_TYPE_OUTBOUND
     */
    private Integer bindType;

    /** 付款方名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String payUnit;

    /** 凭证科目 ID，沿用供应商表已有列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long voucherSubjectId;

    /** 银行代码，按文本保留前导零。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankCode;

    /** 开户行行号，按文本保留前导零。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankNumber;

    /** 企业税号，去首尾空白后在有效供应商中全局唯一。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String enterpriseTaxNumber;

    /** 纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String taxpayerNumber;

    /**
     * 纳税信用评估等级代码（A、B、C、D、E、M）。
     *
     * @see PartnerSupplierEnum#TAX_CREDIT_LEVELS
     */
    private String taxCreditEvaluation;

    /**
     * 合同签约主体与生产场地是否一致：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer cspVsPsConsistency;

    /** 是否指定评估字典值，对应字典 {@code partner_supplier_is_specify}。 */
    private String isSpecify;

    /** 开发能力字典值，对应字典 {@code partner_supplier_dev_cap}。 */
    private String developmentCapability;

    /** 配合度字典值，对应字典 {@code partner_supplier_coop_degree}。 */
    private String cooperationDegree;

    /** 品质等级 JSON 字符串列表，对应字典 {@code partner_supplier_quality_grade}。 */
    @TableField(value = "quality_grade", typeHandler = JacksonTypeHandler.class)
    private List<String> qualityGrade;

    /** 价格档位 JSON 字符串列表，对应字典 {@code partner_supplier_price_tier}。 */
    @TableField(value = "price_tier", typeHandler = JacksonTypeHandler.class)
    private List<String> priceTier;

    /** 供应商评估评分。 */
    private BigDecimal score;

    /** 供应商等级字典值，对应字典 {@code partner_supplier_grade}。 */
    private String grade;

    /** 基本信息主附件文件 ID，逻辑关联 {@code file.id}。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long attachmentFileId;

    /**
     * 普通审核状态：0 未审核、1 已审核。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    private Integer checkState;

    /** 普通审核人用户 ID。 */
    @SerializeAsString
    private Long checkBy;

    /** 普通审核时间。 */
    private LocalDateTime checkTime;

    /**
     * 财务审核状态：0 未审核、1 已审核。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    private Integer financeState;

    /** 财务审核人姓名快照。 */
    private String financeName;

    /** 财务审核时间。 */
    private LocalDateTime financeTime;

    /**
     * 附件列表审核状态：0 未审核、1 已审核。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    private Integer filesState;

    /** 附件列表审核人姓名快照。 */
    private String filesName;

    /** 附件列表审核时间。 */
    private LocalDateTime filesTime;

    /** 数据库生成列有效企业税号，只读不插不改。 */
    @TableField(value = "active_tax_number", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String activeTaxNumber;

    /** 供应商扩展表乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态：0 有效、1 已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}
