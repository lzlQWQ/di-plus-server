package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO.PlainQuantity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Getter;

/**
 * 成品月结按批次列示，所有数量按不可变流水重新计算。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "stockMonth", name = "成品月结报表", purpose = FieldResource.Purpose.OUTPUT, plain = {"id", "extensions"})
public class StockMonthVO {
    /** 已授权的批次行键，始终以字符串传输。 */
    public String id;
    /** 同仓同账簿的成本归集键，仅供财务域汇总有权查看的同货品同单位批次，不对外输出。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    public String costGroup;
    /** 仅用于财务成本结算按已授权成品档案核对真实款号，不在月报接口或审计输出。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    public Long styleId;
    /** 按授权来源商品主键回填的当前档案展示值，非历史过账快照。 */
    public Map<String, String> extensions;
    /** 独立备注由原报表核验来源，按备注资源的逐字段权限投影。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public ReportNotes.Value note;
    /** 管理端使用已核准的批次仓库，沿用仓库标签查看权。 */
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseName")
    public String warehouseId;
    /** 仅同仓且可读取标签的实际库位可作为档案关联来源。 */
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "binName")
    public String binId;
    /** 仓库，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 10)
    public String warehouseName;
    /** 款号，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 11)
    public String itemCode;
    /** 款名，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款名", editable = false, order = 12)
    public String itemName;
    /** 货品规格，复核成品批次及来源档案权限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 24)
    public String skuId;
    /** 品牌，复核成品批次及来源档案权限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = false, order = 25)
    public String brandName;
    /** 子款号，复核成品批次及来源档案权限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款号", editable = false, order = 26)
    public String subItemCode;
    /** 子款名，复核成品批次及来源档案权限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款名", editable = false, order = 27)
    public String subItemName;
    /** 批号，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批号", editable = false, order = 13)
    public String batch;
    /** 库位，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 14)
    public String binName;
    /** 单位，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 15)
    public String unit;
    /** PO，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 16)
    public String po;
    /** 颜色，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 17)
    public String color;
    /** 尺码，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 18)
    public String size;
    /** 规格，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 19)
    public String spec;
    /** 期初数量，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期初数量", editable = false, order = 20)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal opening;
    /** 入库数量，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库数量", editable = false, order = 21)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal inbound;
    /** 出库数量，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库数量", editable = false, order = 22)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal outbound;
    /** 期末数量，受月结和来源双重授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期末数量", editable = false, order = 23)
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal closing;

    /** 仅展示审计的操作及时间，不返回人员标识、日志载荷或快照。 */
    public record History(String time, String operation) {}

    /** 月结状态与可见批次分开返回，当前筛选无匹配行时仍可复核仓库。 */
    @Getter
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "stockMonth", name = "成品月结报表", purpose = FieldResource.Purpose.OUTPUT,
            plain = {"version", "total", "list", "canOperate", "extensionColumns"})
    public static class Page {
        /** 已核准来源及商品字段权限的主档列，不接收前端自报字段。 */
        public List<StockReportVO.SourceColumn> extensionColumns = List.of();
        /** 防止反结、重结之后旧请求改变本仓状态。 */
        public int version;
        /** 当前身份能否操作整仓，仍需单独持有月结或反月结权限。 */
        public boolean canOperate;
        /** 筛选后可见的批次数。 */
        public int total;
        /** 已按权限裁剪的本页明细，导出时为完整筛选结果。 */
        public List<StockMonthVO> list;
        /** 确认操作时展示的仓库沿用行字段权限。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        public String warehouseName;
        /** 下一待结月与已结状态共用授权，不对不可见来源推断首期。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "closed")
        public String nextMonth;
        /** 本仓所选期间的月份。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月份", editable = false, order = 1)
        public String month;
        /** 本仓所选期间的月结状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月结状态", editable = false, order = 2)
        public Boolean closed;
        /** 反结与重算前须解除锁月。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "锁月状态", editable = false, order = 6)
        public Boolean locked;
        /** 本仓所选期间的月结时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月结时间", editable = false, order = 3)
        public String closedTime;
        /** 本仓所选期间的月结人。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月结人", editable = false, order = 4)
        public String closedBy;
        /** 本仓本月最近的月结和反结记录。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月结记录", editable = false, order = 5)
        public List<History> history;
    }
}
