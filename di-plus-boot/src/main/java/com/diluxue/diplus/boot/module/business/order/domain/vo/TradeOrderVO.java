package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/** 面料采购单，按字段授权输出。 */
@Data
@FieldResource(value = "fabricPurchase", purpose = FieldResource.Purpose.OUTPUT, name = "面料采购单")
public class TradeOrderVO implements UserService.ApprovedRow, com.diluxue.diplus.boot.module.system.design.PageDesignService.Row {
    /** 只返回当前用户有权读取的单头扩展值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private java.util.Map<String, List<String>> extensions;

    /** 仅申购单展示，区分订单需求、额外补料和独立申请。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申购类型", editable = true, order = 185)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String requestType;

    /** 勾选后按来源结案余料。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购余料结案", editable = true, order = 186)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean autoCloseOddments;

    /** 选商确认单独授权，实际内容随选商历史按行保存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选商确认", editable = true, order = 191)
    private Boolean selectionConfirmed;

    /** 选商理由单独授权，实际内容随选商历史按行保存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选商理由", editable = true, order = 192)
    private String selectionReason;

    /** 采购复审时间，只在面辅料采购入口可见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购复审时间", editable = false, order = 187)
    private LocalDateTime recheckedAt;

    /** 工厂财审时间，只在面辅料采购入口可见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工厂财审时间", editable = false, order = 188)
    private LocalDateTime factoryFinancedAt;

    /** 订单类别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单类别", editable = true, order = 180)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String orderClass;

    /** 最晚下线日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最晚下线日期", editable = true, order = 181)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate plannedOfflineDate;

    /** 尺寸单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸单位", editable = true, order = 182)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String sizeUnit;

    /** 生产周期方案。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产周期方案", editable = true, order = 183)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String periodName;

    /** 绑定的生产周期主键，沿用生产周期方案查看权限并在服务层按来源范围裁剪。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "periodName")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long periodId;

    /** 付款期数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款期数", editable = true, order = 184)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String paymentStages;
    /** 调整状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调整状态", editable = false, order = 141)
    private String adjustmentStatus;

    /** 调整原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调整原因", editable = true, order = 142)
    private String adjustmentReason;

    /** 驳回说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "驳回说明", editable = true, order = 143)
    private String adjustmentReply;



    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 开单日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = true, order = 1)
    private LocalDate orderDate;

    /** 交货日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = true, order = 2)
    private LocalDate deliveryDate;

    /** 供应商或客户。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商或客户", editable = true, order = 3)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long partyId;

    /** 公司。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司", editable = true, order = 4)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long companyId;

    /** 经办人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "经办人", editable = true, order = 5)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long ownerId;

    /** 币种。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 6)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long currencyId;

    /** 汇率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 7)
    private BigDecimal exchangeRate;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 8)
    private String contactName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 9)
    private String phone;

    /** 仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 10)
    private String warehouse;

    /** 已绑定预警的采购草稿禁止换仓或修改占用维度，来源主键不对外返回。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean warningLinked;

    /** 关联转产订单锁定客户与配码，响应不携带来源编号或主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean sampleLinked;

    /** 受转产来源保护时不开放订单规格选择，不返回来源单号或主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean skuSelectionLocked;

    /** 外部单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部单号", editable = true, order = 11)
    private String externalNo;

    /** 业务类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = true, order = 12)
    private String orderType;

    /** 送货地址。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货地址", editable = true, order = 13)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long deliveryAddressId;

    /** 收货地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地址", editable = true, order = 14)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String deliveryAddress;

    /** 运输方式。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 15)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long transportId;

    /** 送货公司。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货公司", editable = true, order = 16)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long deliveryCompanyId;

    /** 供应商地址。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商地址", editable = true, order = 17)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long supplierAddressId;

    /** 付款方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 18)
    private String payType;

    /** 本方银行账号。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本方银行账号", editable = true, order = 19)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long bankAccountId;

    /** 采购合同抬头。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购合同抬头", editable = true, order = 171)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long contractTitleId;

    /** 合同条款。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 20)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long covenantId;

    /** 条款正文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条款正文", editable = true, order = 21)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String terms;

    /** 税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税率（%）", editable = true, order = 22)
    private BigDecimal taxRate;

    /** 指定加工厂。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "指定加工厂", editable = true, order = 23)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long factoryId;

    /** 品牌。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = true, order = 24)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long brandId;

    /** 执行标准。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "执行标准", editable = true, order = 25)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long standardId;

    /** 客户款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户款号", editable = true, order = 26)
    private String customerStyle;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 27)
    private String remark;

    /** 附件。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件", editable = true, order = 28)
    private List<String> attachmentIds;

    /** 图片文件管理编号，按添加顺序存储。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据图片", editable = true, order = 251)
    private List<String> orderPictures;

    /** 按添加顺序对应图片的备注，空白占位不可省略。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片备注", editable = true, order = 252)
    private List<String> orderPictureNotes;

    /** 展示顺序，必须是当前图片编号的完整排列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片顺序", editable = true, order = 253)
    private List<String> orderPictureSort;

    /** 文件管理返回的图片预览，跟随单据图片权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderPictures")
    private List<FileVO> orderPictureFiles;

    /** 单据明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 29)
    private List<OrderLineVO> lines;

    /** 仅在列表汇总业务可见的原始 PO，不参与保存或合并。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO 汇总", editable = false, order = 90)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String poSummary;

    /** 可见档案编码按明细顺序去重。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料或款号汇总", editable = false, order = 91)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String itemSummary;

    /** 单据编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据编号", editable = false, order = 30)
    private String orderNo;

    /** 单据状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据状态", editable = false, order = 31)
    private String status;

    /** 拒绝原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拒绝原因", editable = true, order = 32)
    private String reason;

    /** 总数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "总数量", editable = false, order = 33)
    private BigDecimal totalQty;

    /** 总金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "总金额", editable = false, order = 34)
    private BigDecimal totalAmount;

    /** 本币金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币金额", editable = false, order = 35)
    private BigDecimal localAmount;

    /** 审核人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 36)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long approvedBy;

    /** 审核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 37)
    private LocalDateTime approvedAt;

    /** 财审人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审人", editable = false, order = 38)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long financeBy;

    /** 财审时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 39)
    private LocalDateTime financeAt;

    /** 供应商或客户快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "partyId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String partyName;

    /** 公司快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "companyId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String companyName;

    /** 经办人快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ownerId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String ownerName;

    /** 币种快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String currencyName;

    /** 送货地址快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryAddressId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String deliveryAddressName;

    /** 运输方式快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transportId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String transportName;

    /** 送货公司快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryCompanyId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String deliveryCompanyName;

    /** 供应商地址快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierAddressId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String supplierAddressName;

    /** 本方银行账号快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankAccountId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String bankAccountName;

    /** 采购合同抬头快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "contractTitleId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String contractTitleName;

    /** 合同条款快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String covenantName;

    /** 指定加工厂快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String factoryName;

    /** 品牌快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String brandName;

    /** 执行标准快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "standardId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String standardName;

    /** 审核人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedBy")
    private String approvedByName;

    /** 财审人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "financeBy")
    private String financeByName;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentIds")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<FileVO> attachmentFiles;
    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 52)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 53)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 54)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 55)
    private LocalDateTime updateTime;


    /** 注意事项。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "注意事项", editable = true, order = 100)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String notice;

    /** 实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实收税点（%）", editable = true, order = 101)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal actualTaxRate;

    /** 开裁日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开裁日期", editable = true, order = 102)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate cutDate;

    /** 分期付款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分期付款", editable = true, order = 103)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<OrderInstallmentVO> installments;

    /** 其他费用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 104)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<OrderExpenseVO> expenses;

    /** 生产订单物料清单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料清单", editable = true, order = 186)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ProductionBomVO> productionBom;

    /** 受单据状态和业务分区各自字段权限约束。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private ProductionReviewVO productionReview;

    /** 本单可见套装组成，供用料子款选择，避免把后加的档案组成写进已保存的订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionBom")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<SuitChoice> suitChoices;

    /** 子款候选只携带必要的父子主键和可见编码。 */
    @FieldResource(value = "productionOrderBom", purpose = FieldResource.Purpose.OUTPUT)
    public record SuitChoice(@FieldProperty("itemId") String setItemId, @FieldProperty String childItemId,
                             @FieldProperty("childItemId") String childItemCode) {}

    /** 生产订单尺寸表。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸表", editable = true, order = 187)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ProductionMeasurementVO> measurements;

    /** 生产订单配比方案。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比方案", editable = true, order = 188)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ProductionRatioPlanVO> ratioPlans;

    /** 生产订单周期节点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期节点", editable = true, order = 189)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ProductionMilestoneVO> milestones;

    /** 交货方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货方式", editable = true, order = 60)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String deliveryType;

    /** 发票类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票类型", editable = true, order = 61)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String invoiceType;

    /** 付款日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款日期", editable = true, order = 62)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate payDate;

    /** 账期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账期", editable = true, order = 63)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String payPeriod;

    /** 收货人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货人", editable = true, order = 64)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String takeMan;

    /** 收货电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货电话", editable = true, order = 65)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String takePhone;

    /** 收货地点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地点", editable = true, order = 66)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String takeAddress;

    /** 发运地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发运地", editable = true, order = 67)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String shipPlace;

    /** 目的地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目的地", editable = true, order = 68)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String destination;

    /** 繁体条款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体条款", editable = true, order = 69)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String termsTw;

    /** 英文条款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文条款", editable = true, order = 70)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String termsEn;

    /** 季节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季节", editable = true, order = 71)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String season;

    /** 年份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "年份", editable = true, order = 72)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String yearName;

    /** 生产要求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产要求", editable = true, order = 73)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String productionRemark;

    /** 包装要求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装要求", editable = true, order = 74)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String packingRemark;

    /** 出厂日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出厂日期", editable = true, order = 151)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate exFactoryDate;

    /** 发货日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发货日期", editable = true, order = 152)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate shipDate;

    /** 延期交货日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "延期交货日期", editable = true, order = 153)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate extendedDate;

    /** 生产周期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产周期", editable = true, order = 154)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer cycleDays;

    /** 生产难度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产难度", editable = true, order = 155)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String difficulty;

    /** 优先级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "优先级", editable = true, order = 156)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String priority;

    /** 波段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "波段", editable = true, order = 157)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String wave;

    /** 业务员。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务员", editable = true, order = 158)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long salesmanId;

    /** 生产跟单。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产跟单", editable = true, order = 159)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long merchandiserId;

    /** 网购订单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "网购订单号", editable = true, order = 160)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String onlineOrderNo;

    /** 采购季节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购季节", editable = true, order = 161)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String purchaseSeason;

    /** 采购波段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购波段", editable = true, order = 162)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String purchaseWave;

    /** 业务员姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "salesmanId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String salesmanName;

    /** 生产跟单姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "merchandiserId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String merchandiserName;


    /** 新建、复制及导入的独立写权限。 */
    @FieldResource(value = "fabricPurchaseCreate", name = "面料采购单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 申购类型新增权独立于编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申购类型", editable = true, order = 185)
        private Boolean requestType;

        /** 新增时必须单独授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购余料结案", editable = true, order = 186)
        private Boolean autoCloseOddments;

        /** 选商确认单独授权，实际内容随选商历史按行保存。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选商确认", editable = true, order = 191)
        private Boolean selectionConfirmed;

        /** 本项仅表示新增授权。理由文本由 TradeOrderAddDTO 接收，随选商历史按行保存。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选商理由", editable = true, order = 192)
        private Boolean selectionReason;


        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单类别", editable = true, order = 180)
        private Boolean orderClass;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最晚下线日期", editable = true, order = 181)
        private Boolean plannedOfflineDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸单位", editable = true, order = 182)
        private Boolean sizeUnit;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产周期方案", editable = true, order = 183)
        private Boolean periodName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款期数", editable = true, order = 184)
        private Boolean paymentStages;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = true, order = 1)
        private Boolean orderDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = true, order = 2)
        private Boolean deliveryDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商或客户", editable = true, order = 3)
        private Boolean partyId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司", editable = true, order = 4)
        private Boolean companyId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "经办人", editable = true, order = 5)
        private Boolean ownerId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 6)
        private Boolean currencyId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 7)
        private Boolean exchangeRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 8)
        private Boolean contactName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 9)
        private Boolean phone;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 10)
        private Boolean warehouse;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部单号", editable = true, order = 11)
        private Boolean externalNo;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = true, order = 12)
        private Boolean orderType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货地址", editable = true, order = 13)
        private Boolean deliveryAddressId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地址", editable = true, order = 14)
        private Boolean deliveryAddress;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 15)
        private Boolean transportId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货公司", editable = true, order = 16)
        private Boolean deliveryCompanyId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商地址", editable = true, order = 17)
        private Boolean supplierAddressId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 18)
        private Boolean payType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本方银行账号", editable = true, order = 19)
        private Boolean bankAccountId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购合同抬头", editable = true, order = 171)
        private Boolean contractTitleId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 20)
        private Boolean covenantId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条款正文", editable = true, order = 21)
        private Boolean terms;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税率（%）", editable = true, order = 22)
        private Boolean taxRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "指定加工厂", editable = true, order = 23)
        private Boolean factoryId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = true, order = 24)
        private Boolean brandId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "执行标准", editable = true, order = 25)
        private Boolean standardId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户款号", editable = true, order = 26)
        private Boolean customerStyle;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 27)
        private Boolean remark;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件", editable = true, order = 28)
        private Boolean attachmentIds;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据图片", editable = true, order = 251)
        private Boolean orderPictures;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片备注", editable = true, order = 252)
        private Boolean orderPictureNotes;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片顺序", editable = true, order = 253)
        private Boolean orderPictureSort;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 29)
        private Boolean lines;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货方式", editable = true, order = 60)
        private Boolean deliveryType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "注意事项", editable = true, order = 100)
        private Boolean notice;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实收税点（%）", editable = true, order = 101)
        private Boolean actualTaxRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开裁日期", editable = true, order = 102)
        private Boolean cutDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分期付款", editable = true, order = 103)
        private Boolean installments;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 104)
        private Boolean expenses;

        /** 新增生产订单物料清单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料清单", editable = true, order = 186)
        private Boolean productionBom;

        /** 新增生产订单尺寸表。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸表", editable = true, order = 187)
        private Boolean measurements;

        /** 新增生产订单配比方案。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比方案", editable = true, order = 188)
        private Boolean ratioPlans;

        /** 新增生产订单周期节点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期节点", editable = true, order = 189)
        private Boolean milestones;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票类型", editable = true, order = 61)
        private Boolean invoiceType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款日期", editable = true, order = 62)
        private Boolean payDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账期", editable = true, order = 63)
        private Boolean payPeriod;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货人", editable = true, order = 64)
        private Boolean takeMan;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货电话", editable = true, order = 65)
        private Boolean takePhone;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地点", editable = true, order = 66)
        private Boolean takeAddress;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发运地", editable = true, order = 67)
        private Boolean shipPlace;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目的地", editable = true, order = 68)
        private Boolean destination;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体条款", editable = true, order = 69)
        private Boolean termsTw;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文条款", editable = true, order = 70)
        private Boolean termsEn;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季节", editable = true, order = 71)
        private Boolean season;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "年份", editable = true, order = 72)
        private Boolean yearName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产要求", editable = true, order = 73)
        private Boolean productionRemark;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装要求", editable = true, order = 74)
        private Boolean packingRemark;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出厂日期", editable = true, order = 151)
        private Boolean exFactoryDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发货日期", editable = true, order = 152)
        private Boolean shipDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "延期交货日期", editable = true, order = 153)
        private Boolean extendedDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产周期", editable = true, order = 154)
        private Boolean cycleDays;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产难度", editable = true, order = 155)
        private Boolean difficulty;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "优先级", editable = true, order = 156)
        private Boolean priority;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "波段", editable = true, order = 157)
        private Boolean wave;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务员", editable = true, order = 158)
        private Boolean salesmanId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产跟单", editable = true, order = 159)
        private Boolean merchandiserId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "网购订单号", editable = true, order = 160)
        private Boolean onlineOrderNo;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购季节", editable = true, order = 161)
        private Boolean purchaseSeason;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购波段", editable = true, order = 162)
        private Boolean purchaseWave;

    }
}
