package com.diluxue.diplus.boot.module.business.progress.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 采购明细进度表。按采购行和业务发生记录分别授权，不公开内部人员主键。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "purchaseProgress", purpose = FieldResource.Purpose.OUTPUT, name = "采购明细进度报表")
public class PurchaseProgressVO {
    /** 采购行主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 采购单主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long orderId;

    /** 管理端只读关联，已同时核验供应商名称与查询权限的当前往来单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("supplierName")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    @Schema(hidden = true)
    private Long supplierId;

    /** 管理端只读关联，与已授权面辅类别及物料编码或名称绑定的物料主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("accessoryFlag")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    @Schema(hidden = true)
    private Long materialId;

    /** 管理端只读关联，当前采购行唯一归属的生产订单主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("productionNo")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    @Schema(hidden = true)
    private Long productionId;

    /** 管理端只读关联，采购行绑定的真实申购行所属申购单头主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("requisitionNo")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    @Schema(hidden = true)
    private Long requisitionId;

    /** 原单并发版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 采购行留痕版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer revision;

    /** 原范围内允许操作。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canOperate;

    /** 原采购单可见动态值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 采购明细原行独立备注，按当前角色可见动态字段裁剪。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private ReportNotes.Value note;

    /** 面辅类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅类型", editable = false, order = 1)
    private Boolean accessoryFlag;

    /** 采购单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购单号", editable = false, order = 2)
    private String orderNo;

    /** 采购状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购状态", editable = false, order = 3)
    private String status;

    /** 开单日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = false, order = 4)
    private LocalDate orderDate;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = false, order = 5)
    private String supplierName;

    /** 物料编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", editable = false, order = 6)
    private String itemCode;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = false, order = 7)
    private String itemName;

    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 8)
    private String spec;

    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 9)
    private String color;

    /** 单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 10)
    private String unitName;

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 11)
    private String po;

    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单号", editable = false, order = 12)
    private String productionNo;

    /** 申购单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申购单号", editable = false, order = 13)
    private String requisitionNo;

    /** 生产行分摊。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产行分摊", editable = false, order = 14)
    private String shares;

    /** 计划需求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划需求", editable = false, order = 15)
    private String plannedQty;

    /** 采购数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购数量", editable = false, order = 16)
    private String quantity;

    /** 已送货。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已送货", editable = false, order = 17)
    private String deliveredQty;

    /** 已收货。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已收货", editable = false, order = 18)
    private String receivedQty;

    /** 已检验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已检验", editable = false, order = 19)
    private String inspectedQty;

    /** 合格数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格数", editable = false, order = 20)
    private String qualifiedQty;

    /** 不合格数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = false, order = 21)
    private String rejectedQty;

    /** 不良退货。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不良退货", editable = false, order = 22)
    private String rejectedReturnQty;

    /** 已入库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已入库", editable = false, order = 23)
    private String stockInQty;

    /** 入库后退货。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库后退货", editable = false, order = 24)
    private String returnedQty;

    /** 净入库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净入库", editable = false, order = 25)
    private String netQty;

    /** 未收在途。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未收在途", editable = false, order = 26)
    private String transitQty;

    /** 在途抵扣。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在途抵扣", editable = false, order = 27)
    private String reservedQty;

    /** 欠交数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "欠交数量", editable = false, order = 28)
    private String pendingQty;

    /** 交货日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = false, order = 29)
    private LocalDate dueDate;

    /** 末次收货。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "末次收货", editable = false, order = 30)
    private LocalDate lastReceiptDate;

    /** 交期差天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交期差天数", editable = false, order = 31)
    private Integer delayDays;

    /** 已复核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已复核", editable = false, order = 32)
    private Boolean reviewed;

    /** 复核人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "复核人", editable = false, order = 33)
    private String reviewerName;

    /** 复核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "复核时间", editable = false, order = 34)
    private LocalDateTime reviewTime;

    /** 未交原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未交原因", editable = true, order = 35)
    private String remark1;

    /** 跟进措施。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "跟进措施", editable = true, order = 36)
    private String remark2;

    /** 承诺交期说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "承诺交期说明", editable = true, order = 37)
    private String remark3;

    /** 检验备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验备注", editable = true, order = 38)
    private String remark4;

    /** 其他。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他", editable = true, order = 39)
    private String remark5;
    /** 超时天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超时天数", editable = true, order = 50)
    private Integer replyOverDays;

    /** 超时扣分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超时扣分", editable = true, order = 51)
    private String replyPoints;

    /** 超时原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超时原因", editable = true, order = 52)
    private String replyReason;

    /** 超时登记时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超时登记时间", editable = false, order = 53)
    private LocalDateTime replyRegisteredAt;

    /** 站内催复时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "站内催复时间", editable = false, order = 54)
    private LocalDateTime replyRemindedAt;
    /** 行结案时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行结案时间", editable = false, order = 55)
    private LocalDateTime lineClosedAt;

    /** 行结案人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行结案人", editable = false, order = 56)
    private String lineClosedBy;

    /** 行结案说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行结案说明", editable = true, order = 57)
    private String lineCloseReason;



    /** 留痕动作。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "留痕动作", editable = false, order = 40)
    private String action;

    /** 操作人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "操作人", editable = false, order = 41)
    private String operatorName;

    /** 操作时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "操作时间", editable = false, order = 42)
    private LocalDateTime operationTime;

    /** 业务追溯。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务追溯", editable = false, order = 43)
    private List<PurchaseTraceVO> traces;
}
