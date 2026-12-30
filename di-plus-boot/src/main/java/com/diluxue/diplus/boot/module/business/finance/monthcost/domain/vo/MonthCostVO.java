package com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO.History;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO.PlainQuantity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;

/**
 * 月成本按批号计价。行主键取自已授权的实际库存批次。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "financeMonthCost", name = "成本盘点与金额月结", purpose = FieldResource.Purpose.OUTPUT, plain = {"id"})
public class MonthCostVO {
    /** 实际批次键。 */
    public String id;
    /** 来自数量账簿的授权货品和单位分组，技术键不返回给客户端。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    public String costGroup;
    /** 独立的公司备注。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public ReportNotes.Value note;
    /** 货品编码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品编码", editable = false, order = 10)
    public String itemCode;
    /** 管理端查看成品货品编码时，按库存账簿已核准的款号读取关联列。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemCode")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(hidden = true)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String styleId;
    /** 同款且允许查看成品规格时附加的规格主键。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemCode")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(hidden = true)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String skuId;
    /** 物料账簿核准的面辅料档案键，和档案类型同时呈现。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemCode")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(hidden = true)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String materialId;
    /** 已授权物料类别对应的档案类型，缺失时禁止推断为面料。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemCode")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(hidden = true)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public Boolean accessoryFlag;
    /** 批号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批号", editable = false, order = 11)
    public String batch;
    /** 期初数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期初数量", editable = false, order = 12)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal opening;
    /** 入库数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库数量", editable = false, order = 13)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal inbound;
    /** 出库数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库数量", editable = false, order = 14)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal outbound;
    /** 期末数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期末数量", editable = false, order = 15)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal closing;
    /** 期初金额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期初金额", editable = false, order = 16)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal openingAmount;
    /** 月成本单价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月成本单价", editable = true, order = 17)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal price;
    /** 期末金额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期末金额", editable = false, order = 18)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal amount;
    /** 调价差额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调价差额", editable = false, order = 19)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal difference;
    /** 财务核对过的该批次当月入库成本金额，缺失时不可当成零。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库成本金额", editable = true, order = 20)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal inboundAmount;
    /** 已授权同货品同单位的期初与入库成本加权平均单价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月加权单价", editable = false, order = 21)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal weightedPrice;
    /** 本批次出库数按同组加权单价测算的金额，不改写原出库单。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加权出库金额", editable = false, order = 22)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal weightedOutboundAmount;

    /** 首次填写月单价独立授权。 */
    @FieldResource(value = "financeMonthCostCreate", name = "成本盘点与金额月结·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 初始盘点价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月成本单价", editable = true, order = 1)
        private Boolean price;
        /** 首次核定该批次入库成本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库成本金额", editable = true, order = 2)
        private Boolean inboundAmount;
    }

    /** 可见整仓状态，汇总仅统计筛选后的授权行。 */
    @Getter
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "financeMonthCost", name = "成本盘点与金额月结", purpose = FieldResource.Purpose.OUTPUT,
            plain = {"total", "version", "stockVersion", "canOperate", "list"})
    public static class Period {
        /** 筛选后批次数。 */
        public int total;
        /** 本期和结转来源的联合版本。 */
        public int version;
        /** 整仓数量版本。 */
        public int stockVersion;
        /** 是否拥有整仓范围，不替代操作授权。 */
        public boolean canOperate;
        /** 分页明细。 */
        public List<MonthCostVO> list;
        /** 账簿。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账簿", editable = false, order = 1)
        public String book;
        /** 仓库。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 2)
        public String warehouseName;
        /** 月份。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月份", editable = false, order = 3)
        public String month;
        /** 数量月结。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量月结", editable = false, order = 4)
        public Boolean stockClosed;
        /** 盘点状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "盘点状态", editable = false, order = 5)
        public String status;
        /** 期末金额合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期末金额合计", editable = false, order = 6)
        @JsonSerialize(converter = PlainQuantity.class)
        public BigDecimal totalAmount;
        /** 调价差额合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调价差额合计", editable = false, order = 7)
        @JsonSerialize(converter = PlainQuantity.class)
        public BigDecimal totalDifference;
        /** 操作记录。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "操作记录", editable = false, order = 8)
        public List<History> history;

    }
}
