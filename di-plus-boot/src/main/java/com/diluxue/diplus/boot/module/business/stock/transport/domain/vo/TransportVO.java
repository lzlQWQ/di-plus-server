package com.diluxue.diplus.boot.module.business.stock.transport.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

/**
 * 预约与装运字段目录。只读计算字段不进入新增目录。
 * @author DiPlus
 * @since 2026/12/29
 */
@FieldResource(value = "stockTransport", name = "预约与装运", purpose = FieldResource.Purpose.OUTPUT)
public class TransportVO extends TransportVOBase {
    /** 新增与修改分开授权。 */
    @FieldResource(value = "stockTransportCreate", name = "预约与装运·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create extends TransportVOBase {}

    /** 多来源单据的逐项授权投影。 */
    public record Record(@JsonValue Map<String, Object> fields) {}

    /** 按已授权条件分页。 */
    public record Listing(long total, List<Record> list) {}

    /**
     * 当前有效来源，原始选择值和可用量不随关联展示改变。
     * @param value 仍为候选自身主键，采购为行键，成品为批次键
     * @param label 来源按当前授权生成的选项标签
     * @param available 十进制可用量，仓库选项无数量
     * @param sourceParentId 仅可见采购行所属的采购单主键
     * @param sourceParentKind 所属采购单的业务资源，面料和辅料独立授权
     * @param itemId 可见成品批次对应的款号主键
     * @param skuId 已按批次与款号核对的规格主键，历史未分规格时省略
     * @param saleId 经装箱计划及库存单两层授权的真实销售出库单键
     * @param saleNumber 同一张销售出库单的可见单号
     * @param visibleRemaining 仅扣减可见同类装运任务的建议量，保存时另按全局占量复核
     */
    public record Source(String value, String label, String available,
                         @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String sourceParentId,
                         @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String sourceParentKind,
                         @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String itemId,
                         @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String skuId,
                         @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String saleId,
                         @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String saleNumber,
                         @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String visibleRemaining) {
        /** 保留已授权的采购或批次键 -> 省略无关的装箱引用和装柜余量。 */
        public Source(String value, String label, String available, String sourceParentId, String sourceParentKind,
                      String itemId, String skuId) {
            // 保持原来源及投影键。
            this(value, label, available, sourceParentId, sourceParentKind, itemId, skuId, null, null, null);
        }

        /** 保留原候选的标识、标签与可用量 -> 省略不适用或未授权的关联键。 */
        public Source(String value, String label, String available) {
            // 原选项不根据文案推测采购、款号和规格归属。
            this(value, label, available, null, null, null, null);
        }
    }

    /** 调运单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调运单号", editable = false, order = 10)
    private Boolean number;
    /** 流程状态，控制 {@link TransportService.State} 的展示和表头查排。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "流程状态", editable = false, order = 30)
    private Boolean status;
    /** 已转入库单。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已转入库单", editable = false, order = 110)
    private Boolean stockDocumentId;
    /** 预计箱数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计箱数", editable = false, order = 160)
    private Boolean boxes;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 190)
    private Boolean createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 200)
    private Boolean updateTime;
}

/** 同字段独立登记新增和修改。 */
abstract class TransportVOBase {
    /** 任务类型，控制 {@link TransportService.Kind} 的展示和表头查排。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务类型", editable = true, order = 20)
    private Boolean kind;
    /** 计划日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划日期", editable = true, order = 40)
    private Boolean date;
    /** 成品仓库。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品仓库", editable = true, order = 50)
    private Boolean warehouseId;
    /** 作业地点或目的地。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "作业地点或目的地", editable = true, order = 60)
    private Boolean destination;
    /** 预约号、柜号或航班。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预约号、柜号或航班", editable = true, order = 70)
    private Boolean reference;
    /** 作业班次与设备。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "作业班次与设备", editable = true, order = 80)
    private Boolean crew;
    /** 空运附件。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "空运附件", editable = true, order = 90)
    private Boolean fileId;
    /** 作业说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "作业说明", editable = true, order = 100)
    private Boolean remark;
    /** 来源类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 120)
    private Boolean sourceType;
    /** 来源单据或行。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据或行", editable = true, order = 130)
    private Boolean sourceId;
    /** 本次数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本次数量", editable = true, order = 140)
    private Boolean quantity;
    /** 整箱件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "整箱件数", editable = true, order = 150)
    private Boolean capacity;
    /** 明细备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 170)
    private Boolean lineRemark;
    /** 装运货品。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "装运货品", editable = true, order = 180)
    private Boolean lines;
}
