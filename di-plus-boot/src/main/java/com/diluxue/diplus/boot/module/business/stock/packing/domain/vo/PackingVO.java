package com.diluxue.diplus.boot.module.business.stock.packing.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 装箱与单件码授权投影，件码、箱贴、来源均独立登记。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@FieldResource(value = "stockPacking", name = "成品装箱与稽查", purpose = FieldResource.Purpose.OUTPUT)
public class PackingVO implements PageDesignService.Row {
    /** 定位主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    public Long id;
    /** 计划版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    public Integer version;
    /** 计划单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划单号", order = 10)
    public String number;
    /** 计划状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划状态", order = 20)
    public String status;
    /** 来源类别。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类别", order = 30)
    public String kind;
    /** 库存单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库存单号", order = 40)
    public String documentNumber;
    /** 仅管理端按可见来源类型和库存单号定位原单，不作创建或更新依据。 */
    @Schema(hidden = true)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "documentNumber")
    public Long documentId;
    /** 每箱上限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱上限", order = 50)
    public Integer capacity;
    /** 计划件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划件数", order = 60)
    public Integer quantity;
    /** 唛头。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "唛头", order = 70, editable = true)
    public String mark;
    /** 联合过账后共用的外箱条码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外箱码", order = 75)
    public String bundleCode;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", order = 80)
    public LocalDateTime createTime;
    /** 箱贴明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱贴明细", order = 90, editable = true)
    public List<Box> boxes;
    /** 主表动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    public Map<String, List<String>> extensions;

    /** 箱码及稽查信息。 */
    @Getter
    @Setter
    @FieldResource(value = "stockPacking", name = "成品装箱与稽查", purpose = FieldResource.Purpose.OUTPUT)
    public static class Box implements DetailColumn {
        /** 定位主键。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        public Long id;
        /** 托盘验箱通过后供服务内部核对的所属计划，单独检查单号字段后方可用于托盘引用。 */
        @JsonIgnore
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        public Long planId;
        /** 箱码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱码", order = 100)
        public String boxCode;
        /** 封箱状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "封箱状态", order = 110)
        public String boxStatus;
        /** 开箱次数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开箱次数", order = 120)
        public Integer openCount;
        /** 毛重公斤。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "毛重公斤", order = 130, editable = true)
        public BigDecimal weight;
        /** 每箱计划数。 */
        @FieldProperty(value = "quantity")
        public Integer quantity;
        /** 单件明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件明细", order = 140)
        public List<Piece> pieces;
        /** 箱贴动态列。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        public Map<String, List<String>> rowExtensions;
    }

    /** 订单单件明细。 */
    @Getter
    @Setter
    @FieldResource(value = "stockPacking", name = "成品装箱与稽查", purpose = FieldResource.Purpose.OUTPUT)
    public static class Piece {
        /** 定位主键。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        public Long id;
        /** 商品唯一码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "商品唯一码", order = 150)
        public String pieceCode;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", order = 160)
        public String sku;
        /** 管理端已授权库存明细实际关联的款号，按货品规格展示权同步裁剪。 */
        @Schema(hidden = true)
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sku")
        public Long itemId;
        /** 管理端同一库存明细的真实配码，不能使用装箱单件主键代替。 */
        @Schema(hidden = true)
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sku")
        public Long skuId;
        /** 已装箱。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已装箱", order = 170)
        public Boolean packed;
        /** 单件码停用。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件码停用", order = 180)
        public Boolean stopped;
    }

    /** 新增填写权。 */
    @Getter
    @Setter
    @FieldResource(value = "stockPackingCreate", name = "成品装箱与稽查·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 来源类别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类别", order = 190, editable = true)
        public Boolean kind;
        /** 库存单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库存单号", order = 200, editable = true)
        public Boolean documentNumber;
        /** 每箱上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱上限", order = 210, editable = true)
        public Boolean capacity;
        /** 唛头。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "唛头", order = 220, editable = true)
        public Boolean mark;
        /** 新发箱贴的扩展值填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱贴明细", order = 230, editable = true)
        public Boolean boxes;
    }
}
