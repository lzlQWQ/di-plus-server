package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.EqualsAndHashCode;

/** 采购单明细，持久化快照。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "trade_order_line", autoResultMap = true)
public class OrderLineEntity extends BaseEntity {
    /** 选商并发校验值，仅随本次草稿传递。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @EqualsAndHashCode.Exclude
    private String selectionStamp;

    /** 按申购行拆分的选商理由，仅由统一选商服务随事件保存。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @EqualsAndHashCode.Exclude
    private String selectionReason;

    /** 拆单行确认不跨行复用，审核重读选商记录。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @EqualsAndHashCode.Exclude
    private Boolean selectionConfirmed;

    /** 引入实裁超额的补料行不可改挂其他裁剪计划。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Long cuttingPlanId;

    /** 固定选单版本，撤审后须重新选单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Integer cuttingPlanVersion;

    /** 申购行建议供应商。采购单实际供应商始终在采购单头。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long suggestedSupplierId;

    /** 申购行余量归属的采购单，仅结案及撤审在锁内更新。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Long closedByPurchaseId;

    /** 来源申购行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long requisitionLineId;

    /** 物料加工耗用行。仅创建时绑定，采购单修改不可改挂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Long processingLineId;

    /** 本行按生产明细键持久化的精确分摊，客户端不得指定。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    private DemandShares demandShares;

    /** 成衣色号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("成衣色号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String orderColorCode;

    /** 成衣颜色。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("成衣颜色")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String orderColor;

    /** 成衣尺码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("成衣尺码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String orderSize;

    /** 订单数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("订单数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal orderQty;

    /** 单耗。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("单耗")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal singleQty;

    /** 计划采购量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("计划采购量")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal plannedQty;

    /** 用量单位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("用量单位")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String usageUnit;

    /** 季节。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("季节")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String lineSeason;

    /** 波段。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("波段")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String lineWave;

    /** 供应商颜色。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("供应商颜色")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String supplierColor;

    /** 用途。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("用途")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String purpose;

    /** 起订量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("起订量")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal minQty;

    /** 价格类型。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("价格类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String priceType;

    /** 物料来源。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("物料来源")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String mateSource;

    /** 旧单仅有生产单号，手填快照不反推来源。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long sourceOrderId;

    /** 取用时的生产订单版本，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer sourceOrderVersion;

    /** 来源生产订单用料行，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceBomId;

    /** 本行引用的生产明细主键，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    private List<String> sourceLineIds;
    /** 申请 PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("申请 PO")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String requestedPo;

    /** 申请件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("申请件数")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal requestedQuantity;



    @TableId
    @SerializeAsString
    private Long id;

    /** 物料或款号。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("物料或款号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long itemId;

    /** 规格。 */
    @DataChangeLogFieldLabel("规格")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String spec;

    /** 颜色。 */
    @DataChangeLogFieldLabel("颜色")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String color;

    /** 尺码。 */
    @DataChangeLogFieldLabel("尺码")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sizeName;

    /** 手工生产明细主动选定的货品规格，旧行及仅录配码的行留空。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("订单规格")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long skuId;

    /** 锁内验证通过的规格版本，未改选时保留原值。 */
    @DataChangeLogFieldLabel("订单规格版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer skuVersion;

    /** 原单选定时的主条码，不能随档案改码而覆盖。 */
    @DataChangeLogFieldLabel("订单规格条码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String skuBarcode;

    /** 单位。 */
    @DataChangeLogFieldLabel("单位")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String unitName;

    /** 数量。 */
    @DataChangeLogFieldLabel("数量")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;

    /** 单价。 */
    @DataChangeLogFieldLabel("单价")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal price;

    /** 匹数。 */
    @DataChangeLogFieldLabel("匹数")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer rolls;

    /** 明细交期。 */
    @DataChangeLogFieldLabel("明细交期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate dueDate;

    /** 明细备注。 */
    @DataChangeLogFieldLabel("明细备注")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String note;

    /** 单据。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("单据")
    private Long orderId;

    /** 行号。 */
    @DataChangeLogFieldLabel("行号")
    private Integer positionNo;

    /** 档案编码。 */
    @DataChangeLogFieldLabel("档案编码")
    private String itemCode;

    /** 档案名称。 */
    @DataChangeLogFieldLabel("档案名称")
    private String itemName;

    /** 金额。 */
    @DataChangeLogFieldLabel("金额")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal amount;


    /** 色号。 */
    @DataChangeLogFieldLabel("色号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String colorCode;

    /** 供应商色号。 */
    @DataChangeLogFieldLabel("供应商色号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplierColorCode;

    /** 供应商料号。 */
    @DataChangeLogFieldLabel("供应商料号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplierItemCode;

    /** 批号。 */
    @DataChangeLogFieldLabel("批号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String batchNo;

    /** 克重。 */
    @DataChangeLogFieldLabel("克重")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal weight;

    /** 幅宽。 */
    @DataChangeLogFieldLabel("幅宽")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal width;

    /** 损耗率（%）。 */
    @DataChangeLogFieldLabel("损耗率（%）")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal lossRate;

    /** 超交比例（%）。 */
    @DataChangeLogFieldLabel("超交比例（%）")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal overRate;

    /** 供应商单位。 */
    @DataChangeLogFieldLabel("供应商单位")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplierUnit;

    /** 换算率。 */
    @DataChangeLogFieldLabel("换算率")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal unitRate;

    /** 供应商数量。 */
    @DataChangeLogFieldLabel("供应商数量")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal supplierQty;

    /** 供应商单价。 */
    @DataChangeLogFieldLabel("供应商单价")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal supplierPrice;

    /** 计划交期。 */
    @DataChangeLogFieldLabel("计划交期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate plannedDueDate;

    /** 使用部位。 */
    @DataChangeLogFieldLabel("使用部位")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String part;

    /** 纸筒。 */
    @DataChangeLogFieldLabel("纸筒")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal paperWeight;

    /** 空差。 */
    @DataChangeLogFieldLabel("空差")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal tareWeight;

    /** 整布重量。 */
    @DataChangeLogFieldLabel("整布重量")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal rollWeight;

    /** 每公斤米数。 */
    @DataChangeLogFieldLabel("每公斤米数")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal metersPerKg;

    /** 净价。 */
    @DataChangeLogFieldLabel("净价")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal netPrice;

    /** 生产单号。 */
    @DataChangeLogFieldLabel("生产单号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String productionNo;

    /** 款号。 */
    @DataChangeLogFieldLabel("款号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String styleCode;

    /** PO。 */
    @DataChangeLogFieldLabel("PO")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String po;

    /** 客户色号。 */
    @DataChangeLogFieldLabel("客户色号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String customerColorCode;

    /** 客户颜色。 */
    @DataChangeLogFieldLabel("客户颜色")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String customerColor;

    /** 生产订单英文颜色，按本次订单原文保存，不回写款号。 */
    @DataChangeLogFieldLabel("英文颜色")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String colorNameEn;

    /** 国家地区。 */
    @DataChangeLogFieldLabel("国家地区")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String countryName;

    /** 装运港。 */
    @DataChangeLogFieldLabel("装运港")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String loadPort;

    /** 目的港。 */
    @DataChangeLogFieldLabel("目的港")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String arrivalPort;

    /** 运输方式。 */
    @DataChangeLogFieldLabel("运输方式")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String transportName;

    /** 原交期。 */
    @DataChangeLogFieldLabel("原交期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate originalDueDate;

    /** 工厂交期。 */
    @DataChangeLogFieldLabel("工厂交期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate factoryDueDate;

    /** 渠道。 */
    @DataChangeLogFieldLabel("渠道")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String channel;

    /** 正唛。 */
    @DataChangeLogFieldLabel("正唛")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String mainMark;

    /** 侧唛。 */
    @DataChangeLogFieldLabel("侧唛")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String sideMark;

    /** 成本价。 */
    @DataChangeLogFieldLabel("成本价")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal costPrice;

    /** 加工单价。 */
    @DataChangeLogFieldLabel("加工单价")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal processingPrice;

    /** 报关单价。 */
    @DataChangeLogFieldLabel("报关单价")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal customsPrice;

    /** 配比。 */
    @DataChangeLogFieldLabel("配比")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal ratio;

    /** 配比数量。 */
    @DataChangeLogFieldLabel("配比数量")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer ratioQty;

    @Version
    private Integer version;

    @TableLogic
    private Boolean deleted;
}
