package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面料采购单，持久化快照。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "trade_order", autoResultMap = true)
public class TradeOrderEntity extends BaseEntity {
    /** 选商并发校验值，仅随本次草稿传递。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @EqualsAndHashCode.Exclude
    private String selectionStamp;


    /** 生产订单分区审核与下发状态。历史订单未设置时按空集合处理。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("生产订单提交与分区审核")
    private java.util.Set<String> productionReviews;

    /** 仅生产订单保留组成、用量和规格对照，禁止由客户端传入。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private SuitData suitData;

    /** 订单套装版本，普通订单或历史未冻结订单可为空。 */
    public record SuitData(List<SuitPart> parts) {}

    /** 子款归属和计量固定于订单，档案仅用于再次核对有效性和范围。 */
    public record SuitPart(Long id, Long setItemId, Long childItemId, Integer quantity,
                           Boolean primaryFlag, Integer sortOrder, List<SuitPair> mappings) {}

    /** 只冻结本单可用的规格主键关系，不携带条码、名称或价格。 */
    public record SuitPair(Long setSkuId, Long childSkuId) {}

    /** 自动预付款关联仅由锁定采购单后的自动化流程维护。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long autoPrepaymentId;

    /** 用生成时的最终版本识别后续人工改动。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer autoPrepaymentVersion;

    /** 即使公司配置变化，仍按原触发节点处理反向操作。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String autoPrepaymentStage;

    /** 计划与生产订单共用版本，避免审批期间调整生产明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("物料计划已审核")
    private Boolean materialPlanApproved;
    /** 仅部分审核时记录 BOM 与生产明细键，整单通过仍沿用原审核标记。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("物料计划已审核行")
    private java.util.Set<String> materialPlanRows;

    /** 确认与审核互相独立，撤审后保留备料确认。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("物料计划已确认备料行")
    private java.util.Set<String> materialConfirmedRows;

    /** 旧单保留整单审核结果，部分通过时严格按 BOM 和配码明细取交集。 */
    public boolean planApproved(Long bomId, String lineId) {
        return Boolean.TRUE.equals(materialPlanApproved)
                || materialPlanRows != null && materialPlanRows.contains(bomId + ":" + lineId);
    }

    /** 用料及配码存在审核或确认时，不允许重建来源使原行失效。 */
    public boolean planLocked() {
        return Boolean.TRUE.equals(materialPlanApproved) || materialPlanRows != null && !materialPlanRows.isEmpty()
                || materialConfirmedRows != null && !materialConfirmedRows.isEmpty();
    }
    /** 审核时按来源结案余料。 */
    @DataChangeLogFieldLabel("采购余料结案")
    private Boolean autoCloseOddments;

    /** 申购区分订单需求、补料及独立申请，其他单据保持空值。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("申购类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String requestType;

    /** 订单类别。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("订单类别")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String orderClass;

    /** 最晚下线日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("最晚下线日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate plannedOfflineDate;

    /** 尺寸单位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("尺寸单位")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sizeUnit;

    /** 生产周期方案。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("生产周期方案")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String periodName;

    /** 绑定的生产周期档案主键，历史纯文本订单留空。 */
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("生产周期主键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long periodId;

    /** 付款期数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("付款期数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String paymentStages;
    /** 调整状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("调整状态")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String adjustmentStatus;

    /** 调整原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("调整原因")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String adjustmentReason;

    /** 驳回说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("驳回说明")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String adjustmentReply;



    @TableId
    @SerializeAsString
    private Long id;

    /** 开单日期。 */
    @DataChangeLogFieldLabel("开单日期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate orderDate;

    /** 交货日期。 */
    @DataChangeLogFieldLabel("交货日期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate deliveryDate;

    /** 供应商或客户。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("供应商或客户")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long partyId;

    /** 公司。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("公司")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long companyId;

    /** 经办人。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("经办人")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerId;

    /** 币种。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("币种")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long currencyId;

    /** 汇率。 */
    @DataChangeLogFieldLabel("汇率")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal exchangeRate;

    /** 联系人。 */
    @DataChangeLogFieldLabel("联系人")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String contactName;

    /** 联系电话。 */
    @DataChangeLogFieldLabel("联系电话")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String phone;

    /** 仓库。 */
    @DataChangeLogFieldLabel("仓库")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String warehouse;

    /** 外部单号。 */
    @DataChangeLogFieldLabel("外部单号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String externalNo;

    /** 业务类型。 */
    @DataChangeLogFieldLabel("业务类型")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String orderType;

    /** 送货地址。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("送货地址")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long deliveryAddressId;

    /** 收货地址。 */
    @DataChangeLogFieldLabel("收货地址")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String deliveryAddress;

    /** 运输方式。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("运输方式")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long transportId;

    /** 送货公司。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("送货公司")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long deliveryCompanyId;

    /** 供应商地址。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("供应商地址")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long supplierAddressId;

    /** 付款方式。 */
    @DataChangeLogFieldLabel("付款方式")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String payType;

    /** 本方银行账号。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("本方银行账号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long bankAccountId;

    /** 采购合同抬头。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("采购合同抬头")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long contractTitleId;

    /** 合同条款。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("合同条款")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long covenantId;

    /** 条款正文。 */
    @DataChangeLogFieldLabel("条款正文")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String terms;

    /** 税率（%）。 */
    @DataChangeLogFieldLabel("税率（%）")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal taxRate;

    /** 指定加工厂。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("指定加工厂")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long factoryId;

    /** 品牌。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("品牌")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long brandId;

    /** 执行标准。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("执行标准")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long standardId;

    /** 客户款号。 */
    @DataChangeLogFieldLabel("客户款号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String customerStyle;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    /** 附件。 */
    @DataChangeLogFieldLabel("附件")
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private List<String> attachmentIds;

    /** 图片文件管理编号，按添加顺序存储。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("单据图片")
    private List<String> orderPictures;

    /** 按添加顺序对应图片的备注，空白占位不可省略。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("图片备注")
    private List<String> orderPictureNotes;

    /** 展示顺序，必须是当前图片编号的完整排列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("图片顺序")
    private List<String> orderPictureSort;

    /** 类型。 */
    @DataChangeLogFieldLabel("类型")
    private String kind;

    /** 建档部门。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("建档部门")
    private Long departmentId;

    /** 单据编号。 */
    @DataChangeLogFieldLabel("单据编号")
    private String orderNo;

    /** 单据状态。 */
    @DataChangeLogFieldLabel("单据状态")
    private String status;

    /** 仅由收发达量结案写入。来源为自制入库、整件外协入库或销售出库，手工结案不填写。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String stockCloseKind;

    /** 当时适用的百分数，逆向操作沿用，避免日后变更设置误开单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal stockCloseRatio;

    /** 拒绝原因。 */
    @DataChangeLogFieldLabel("拒绝原因")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reason;

    /** 总数量。 */
    @DataChangeLogFieldLabel("总数量")
    private BigDecimal totalQty;

    /** 总金额。 */
    @DataChangeLogFieldLabel("总金额")
    private BigDecimal totalAmount;

    /** 本币金额。 */
    @DataChangeLogFieldLabel("本币金额")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal localAmount;

    /** 审核人。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("审核人")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long approvedBy;

    /** 审核时间。 */
    @DataChangeLogFieldLabel("审核时间")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;

    /** 采购复审时间，撤销后显式清空。 */
    @DataChangeLogFieldLabel("采购复审时间")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime recheckedAt;

    /** 工厂财审时间，撤销后显式清空。 */
    @DataChangeLogFieldLabel("工厂财审时间")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime factoryFinancedAt;

    /** 财审人。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("财审人")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long financeBy;

    /** 财审时间。 */
    @DataChangeLogFieldLabel("财审时间")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime financeAt;

    /** 供应商或客户快照。 */
    @DataChangeLogFieldLabel("供应商或客户快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String partyName;

    /** 公司快照。 */
    @DataChangeLogFieldLabel("公司快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String companyName;

    /** 经办人快照。 */
    @DataChangeLogFieldLabel("经办人快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String ownerName;

    /** 币种快照。 */
    @DataChangeLogFieldLabel("币种快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String currencyName;

    /** 送货地址快照。 */
    @DataChangeLogFieldLabel("送货地址快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryAddressName;

    /** 运输方式快照。 */
    @DataChangeLogFieldLabel("运输方式快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String transportName;

    /** 送货公司快照。 */
    @DataChangeLogFieldLabel("送货公司快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryCompanyName;

    /** 供应商地址快照。 */
    @DataChangeLogFieldLabel("供应商地址快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String supplierAddressName;

    /** 本方银行账号快照。 */
    @DataChangeLogFieldLabel("本方银行账号快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankAccountName;

    /** 采购合同抬头快照。 */
    @DataChangeLogFieldLabel("采购合同抬头快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String contractTitleName;

    /** 合同条款快照。 */
    @DataChangeLogFieldLabel("合同条款快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String covenantName;

    /** 指定加工厂快照。 */
    @DataChangeLogFieldLabel("指定加工厂快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String factoryName;

    /** 品牌快照。 */
    @DataChangeLogFieldLabel("品牌快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String brandName;

    /** 执行标准快照。 */
    @DataChangeLogFieldLabel("执行标准快照")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String standardName;



    /** 注意事项。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("注意事项")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String notice;

    /** 实收税点（%）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("实收税点（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal actualTaxRate;

    /** 开裁日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("开裁日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate cutDate;

    /** 分期付款。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("分期付款")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<OrderInstallmentEntity> installments;

    /** 其他费用。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("其他费用")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<OrderExpenseEntity> expenses;

    /** 生产订单物料清单，仅随单头事务装配。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("物料清单")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductionBomEntity> productionBom;

    /** 生产订单尺寸表，仅随单头事务装配。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("尺寸表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductionMeasurementEntity> measurements;

    /** 生产订单配比方案，仅随单头事务装配。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("配比方案")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductionRatioPlanEntity> ratioPlans;

    /** 生产订单周期节点，仅随单头事务装配。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("周期节点")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductionMilestoneEntity> milestones;

    /** 交货方式。 */
    @DataChangeLogFieldLabel("交货方式")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryType;

    /** 发票类型。 */
    @DataChangeLogFieldLabel("发票类型")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceType;

    /** 付款日期。 */
    @DataChangeLogFieldLabel("付款日期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate payDate;

    /** 账期。 */
    @DataChangeLogFieldLabel("账期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String payPeriod;

    /** 收货人。 */
    @DataChangeLogFieldLabel("收货人")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String takeMan;

    /** 收货电话。 */
    @DataChangeLogFieldLabel("收货电话")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String takePhone;

    /** 收货地点。 */
    @DataChangeLogFieldLabel("收货地点")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String takeAddress;

    /** 发运地。 */
    @DataChangeLogFieldLabel("发运地")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String shipPlace;

    /** 目的地。 */
    @DataChangeLogFieldLabel("目的地")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String destination;

    /** 繁体条款。 */
    @DataChangeLogFieldLabel("繁体条款")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String termsTw;

    /** 英文条款。 */
    @DataChangeLogFieldLabel("英文条款")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String termsEn;

    /** 季节。 */
    @DataChangeLogFieldLabel("季节")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String season;

    /** 年份。 */
    @DataChangeLogFieldLabel("年份")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String yearName;

    /** 生产要求。 */
    @DataChangeLogFieldLabel("生产要求")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String productionRemark;

    /** 包装要求。 */
    @DataChangeLogFieldLabel("包装要求")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String packingRemark;

    /** 出厂日期。 */
    @DataChangeLogFieldLabel("出厂日期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate exFactoryDate;

    /** 发货日期。 */
    @DataChangeLogFieldLabel("发货日期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate shipDate;

    /** 延期交货日期。 */
    @DataChangeLogFieldLabel("延期交货日期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate extendedDate;

    /** 生产周期。 */
    @DataChangeLogFieldLabel("生产周期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer cycleDays;

    /** 生产难度。 */
    @DataChangeLogFieldLabel("生产难度")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String difficulty;

    /** 优先级。 */
    @DataChangeLogFieldLabel("优先级")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String priority;

    /** 波段。 */
    @DataChangeLogFieldLabel("波段")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String wave;

    /** 业务员。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("业务员")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long salesmanId;

    /** 生产跟单。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("生产跟单")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long merchandiserId;

    /** 网购订单号。 */
    @DataChangeLogFieldLabel("网购订单号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String onlineOrderNo;

    /** 采购季节。 */
    @DataChangeLogFieldLabel("采购季节")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String purchaseSeason;

    /** 采购波段。 */
    @DataChangeLogFieldLabel("采购波段")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String purchaseWave;

    /** 业务员姓名。 */
    @DataChangeLogFieldLabel("业务员姓名")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String salesmanName;

    /** 生产跟单姓名。 */
    @DataChangeLogFieldLabel("生产跟单姓名")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String merchandiserName;


    @Version
    private Integer version;

    @TableLogic
    private Boolean deleted;
}
