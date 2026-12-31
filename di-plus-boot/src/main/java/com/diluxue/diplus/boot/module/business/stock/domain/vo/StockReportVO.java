package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.util.StdConverter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Getter;

/**
 * 库存报表授权后的展示行。未授权与不适用的字段均不生成键，数量转为无指数、无多余尾零的精确字符串。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockReportVO {
    /** 汇总行的分组键或明细行的批次主键。 */
    public String id;
    /** 管理端按可见仓库联动档案，使用真实仓库键。 */
    @Schema(hidden = true)
    public String warehouseId;
    /** 仅实际批次返回已通过同仓校验的库位键。 */
    @Schema(hidden = true)
    public String binId;
    /** 可见制单号对应的单头键，不能用执行行键代替。 */
    @Schema(hidden = true)
    public String mpsId;
    /** 预警汇总行对应的安全库存单头键，与预警规则行键分离。 */
    @Schema(hidden = true)
    public String safetyId;
    /** 仓库。 */
    public String warehouseName;
    /** 商品类别。 */
    public String category;
    /** 商品编码。 */
    public String itemCode;
    /** 商品名称。 */
    public String itemName;
    /** 货品规格，复核成品批次及来源档案权限。 */
    public String skuId;
    /** 品牌，复核成品批次及来源档案权限。 */
    public String brandName;
    /** 子款号，复核成品批次及来源档案权限。 */
    public String subItemCode;
    /** 子款名，复核成品批次及来源档案权限。 */
    public String subItemName;
    /** 单位。 */
    public String unit;
    /** 原库存批次关联的制单编号。 */
    public String mpsNo;
    /** PO。 */
    public String po;
    /** 颜色。 */
    public String color;
    /** 尺码。 */
    public String size;
    /** 仅预警主表按当前已授权物料档案精确投影。 */
    public String materialBarcode;
    /** 规格。 */
    public String spec;
    /** 库位。 */
    public String binName;
    /** 批号。 */
    public String batch;
    /** 实存数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal balance;
    /** 占用数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal reserved;
    /** 可用数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal available;
    /** 最后入库时间。 */
    public String lastInboundTime;
    /** 最后出库时间。 */
    public String lastOutboundTime;
    /** 库龄（天）。 */
    public String ageDays;
    /** 期初数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal opening;
    /** 入库数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal inbound;
    /** 出库数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal outbound;
    /** 期末数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal closing;
    /** 安全下限。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal lowerQuantity;
    /** 安全上限。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal upperQuantity;
    /** 预警状态。 */
    public String warningStatus;
    /** 仅含已授权商品主档的可见列表列，以来源资源区分同名字段。 */
    public Map<String, String> extensions;
    /** 独立备注由原报表核验来源，按备注资源的逐字段权限投影。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public ReportNotes.Value note;

    /** 服务端发布的表头契约，不下发字典原值、人员主键或编辑权限。 */
    public record SourceColumn(String key, String title, boolean searchable, boolean numeric) {}

    /** 当前筛选范围内的报表分页。 */
    public record Page(List<StockReportVO> list, long total, List<SourceColumn> extensionColumns) {
        /** 不展示档案列的嵌入反查仍沿用原投影。 */
        public Page(List<StockReportVO> list, long total) {
            this(list, total, List.of());
        }
    }

    /** 单个批次的流水分页。 */
    public record Events(List<Event> list, long total) {}

    /** 授权流水不包含来源主键或人员标识。仅管理端专账允许在动作旁附上已获授权的业务和单号。 */
    @Getter
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Event {
        /** 流水主键。 */
        public String id;
        /** 过账时间。 */
        public String eventTime;
        /** 流水动作。 */
        public String actionName;
        /** 专用台账的原单辅助文字。无权、断链、开放平台和导出均不携带。 */
        public String movementSource;
        /** 变动数量。 */
        @JsonSerialize(converter = PlainQuantity.class)
        public BigDecimal delta;
        /** 变动后实存。 */
        @JsonSerialize(converter = PlainQuantity.class)
        public BigDecimal runningBalance;
    }

    /** 与 Excel 同口径，避免接口将零或极小数量转为科学计数法。 */
    public static final class PlainQuantity extends StdConverter<BigDecimal, String> {
        /** 始终输出精确十进制字符串，不补无效小数位。 */
        @Override
        public String convert(BigDecimal value) {
            return value.stripTrailingZeros().toPlainString();
        }
    }
}
