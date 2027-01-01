package com.diluxue.diplus.boot.module.business.track.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 生产订单进度。数量均按可见来源计算，缺权不能按零处理。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "orderTrack", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单进度")
public class OrderTrackVO {
    /** 已生效的生产订单状态，用于限定统计母集和导出显示。 */
    @Getter
    @RequiredArgsConstructor
    public enum Status implements BaseEnum {
        /** 业务审核通过。 */
        APPROVED("已审核"),
        /** 完成财审。 */
        FINANCED("已财审"),
        /** 已结束但保留历史进度。 */
        CLOSED("已结案");

        /** 生产订单中文状态。 */
        private final String desc;

        /** 读取枚举名称 -> 与原生产订单存储的状态码保持一致。 */
        @Override
        public String getValue() {
            // 生产订单状态码即枚举名。
            return name();
        }
    }

    /** 订单、分色分码行或加工厂汇总的主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 生产订单标识。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long orderId;

    /** 来源生产订单动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 生产订单配码原行独立备注，按当前角色可见动态字段裁剪。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private ReportNotes.Value note;

    /** 原单行在部门及创建人写范围内，本人关联只读不能填写备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canOperate;

    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单号", editable = false, order = 1)
    private String orderNo;

    /** 外部单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部单号", editable = false, order = 2)
    private String externalNo;

    /** 生产订单状态，参见 {@link Status}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单状态", editable = false, order = 3)
    private String status;

    /** 开单日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = false, order = 4)
    private LocalDate orderDate;

    /** 交货日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = false, order = 5)
    private LocalDate dueDate;

    /** 指定加工厂，沿用生产订单来源查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrder", value = "factoryId")
    private String factoryName;

    /** 按厂归并后可见的订单数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "orderNo")
    private Integer orderCount;

    /** 按厂对可见的款号去重计数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "itemCode")
    private Integer itemCount;

    /** 工厂交期，沿用生产订单来源查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderLine", value = "factoryDueDate")
    private LocalDate factoryDueDate;

    /** 当前节点，沿用生产订单来源查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderMilestone", value = "nodeName")
    private String nodeName;

    /** 节点计划日期，沿用生产订单来源查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderMilestone", value = "plannedDate")
    private LocalDate plannedDate;

    /** 节点完成日期，沿用生产订单来源查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderMilestone", value = "actualDate")
    private LocalDate actualDate;

    /** 节点进度，沿用生产订单来源查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderMilestone", value = "actualDate")
    private String nodeState;

    /** 节点跟单备注，沿用生产订单来源查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderMilestone", value = "remark")
    private String nodeRemark;

    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 6)
    private String itemCode;

    /** 款名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款名", editable = false, order = 7)
    private String itemName;

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 8)
    private String po;

    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 9)
    private String color;

    /** 生产订单行显式选择的规格主键，受款号、品牌、子款与条码权限限制。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(resource = "productionOrderLine", value = "skuId")
    private Long skuId;

    /** 下单时的条码，不能用当前相同色码的条码替代。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderLine", value = "skuId")
    private String skuBarcode;

    /** 来源销售规格的当前已审条码，须同时核验销售行与产品范围。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderLine", value = "skuId")
    private String salesSkuBarcode;

    /** 只在可核验的行上区分已选与未选规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderLine", value = "skuId")
    private Boolean skuRecorded;

    /** 原生产订单行色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderLine", value = "colorCode")
    private String colorCode;

    /** 同色同码可按交期拆分，使用订单行交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderLine", value = "dueDate")
    private LocalDate lineDueDate;

    /** 原单行单价，沿用订单单价授权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrderLine", value = "price")
    private String price;

    /** 原生产订单的生产周期天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "productionOrder", value = "cycleDays")
    private Integer cycleDays;

    /** 尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 10)
    private String size;

    /** 订单数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单数量", editable = false, order = 11)
    private String quantity;

    /** 下达数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "下达数量", editable = false, order = 12)
    private String issuedQty;

    /** 已经审核生效的排产数量，锁定草稿不计入。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审排产量", editable = false, order = 25)
    private String scheduledQty;

    /** 关联生产明细最后一次有效排产的工作日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "末次排产日", editable = false, order = 26)
    private LocalDate lastScheduledDate;

    /** 报工合格数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报工合格数", editable = false, order = 13)
    private String reportedQty;

    /** 外协净收数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外协净收数量", editable = false, order = 14)
    private String outsourcedQty;

    /** 成品净入库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品净入库", editable = false, order = 15)
    private String stockInQty;

    /** 待完工数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待完工数量", editable = false, order = 16)
    private String pendingQty;

    /** 完工率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "完工率（%）", editable = false, order = 17)
    private String completionRate;

    /** 已完工。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已完工", editable = false, order = 18)
    private Boolean completed;

    /** 交期逾期未完。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交期逾期未完", editable = false, order = 19)
    private Boolean overdue;

    /** 用料项数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料项数", editable = false, order = 20)
    private Integer materialCount;

    /** 齐料项数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "齐料项数", editable = false, order = 21)
    private Integer readyCount;

    /** 已齐料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已齐料", editable = false, order = 22)
    private Boolean ready;

    /** 分色分码进度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分色分码进度", editable = false, order = 23)
    private List<OrderTrackVO> lines;

    /** 齐料明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "齐料明细", editable = false, order = 24)
    private List<OrderTrackMaterialVO> materials;

    /** 自制整件入库按原入库行核对。只在指定订单详情主动请求，另验每一层来源和派生数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("stockInQty")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<SelfReceipt> selfReceipts;

    /**
     * 仅返回已过账自制入库的核对凭据，不复制库存批次、条码、员工、仓库、金额或扩展字段。
     * @param id 入库明细的字符串主键，一次报工的分批入库按此键区分
     * @param productionLineId 本次授权详情中的生产配码行字符串主键
     * @param date 入库单业务日，不以创建日补填
     * @param number 入库单号
     * @param sequence 入库原行的行序
     * @param progressNumber 生产报工单号
     * @param mpsNumber 来源制单号，直接关联排产的历史记录可为空
     * @param mpsSeq 制单原行的行序，无制单时为空
     * @param quantity 该笔已过账整件数量，十进制字符串
     * @author DiPlus
     * @since 2027/01/01
     */
    public record SelfReceipt(String id, String productionLineId, LocalDate date, String number, Integer sequence,
                              String progressNumber, String mpsNumber, Integer mpsSeq, String quantity) {}
}
