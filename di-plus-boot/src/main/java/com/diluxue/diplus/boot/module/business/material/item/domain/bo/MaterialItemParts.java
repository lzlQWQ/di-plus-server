package com.diluxue.diplus.boot.module.business.material.item.domain.bo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.HashSet;
import java.util.Set;
import lombok.EqualsAndHashCode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import lombok.Data;

/** 面辅料独占的有序值列表。关联键、行序与审计字段均由主档维护。 */
public final class MaterialItemParts {
    public interface Identified extends DetailColumn {
        Long getId();
        void setId(Long id);
    }
    private MaterialItemParts() {}

    /** 色号和名称只属于当前物料。来源行复用已核验的本端编号和原始序号。 */
    @Data
    public static class Color {
        private String id;
        private String code;
        private String name;
        private Integer sortOrder;

        /** 仅接收服务经来源对照校验后设置，客户端不能借此传入其他物料的行号。 */
        @JsonIgnore
        private transient boolean fromSource;
    }

    /** 物料提交的货位组合。行主键仅用于定位此物料原有行。 */
    @Data
    public static class Location {
        /** 新建时不传。 */
        @SerializeAsString
        private Long id;

        /** 引用本档规格名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, value = "locationSpecName", name = "货位规格", editable = true, order = 91)
        private String specName;

        /** 引用本档能唯一确定颜色的色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, value = "locationColorCode", name = "货位色号", editable = true, order = 92)
        private String colorCode;

        /** 所选库位。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位库位", editable = true, order = 93)
        private Long locationId;
    }

    /** 货位详情只显示已授权标签，归属按库位当前位置解析。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @FieldResource(value = "materialItem", purpose = FieldResource.Purpose.OUTPUT, plain = {"id"})
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class LocationView extends Location {
        /** 可见库位名。 */
        @FieldProperty(value = "locationId")
        private String locationName;

        /** 当前所属仓。 */
        @SerializeAsString
        @FieldProperty(value = "locationId")
        private Long warehouseId;

        /** 仓库名称。 */
        @FieldProperty(value = "locationId")
        private String warehouseName;

        /** 只有查看两处状态时才展示组合是否仍可选。 */
        @FieldProperty(value = "locationId")
        private Boolean enabled;
    }

    /** 成分明细。 */
    @Data
    public static class Element implements Identified {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;


        /** 层次。 */
        private String levelName;

        /** 成分名称。 */
        private String name;

        /** 英文名称。 */
        private String nameEn;

        /** 占比。 */
        private BigDecimal ratio;

        /** 备注。 */
        private String remark;
    }

    /** 扩展属性。 */
    @Data
    public static class Attribute implements Identified {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;


        /** 属性名称。 */
        private String name;

        /** 属性值。 */
        private String valueText;
    }

    /** 风险评估。 */
    @Data
    public static class Risk implements Identified {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;


        /** 风险类型。 */
        private String riskType;

        /** 风险内容。 */
        private String content;

        /** 应对方案。 */
        private String advice;

        /** 备注。 */
        private String remark;
    }

    /** 图档说明。 */
    @Data
    public static class FileNote {

        /** 文件 ID。 */
        @SerializeAsString
        private Long fileId;

        /** 显示名称。 */
        private String name;

        /** 说明。 */
        private String remark;

        /** 标注。 */
        private String note;

        /** 竖版。 */
        private Boolean portrait;
    }

    /** 规格明细。 */
    @Data
    public static class Spec implements Identified {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;


        /** 规格名称。 */
        private String name;

        /** 规格编码。 */
        private String code;

        /** 规格说明。 */
        private String remark;

        /** 仅更新原规格时保留行键，新增由服务端发号。 */
        @SerializeAsString
        private Long id;

        /** 衣智序号可能不连续，仅在内部写入和回读时使用；页面仍按列表位置排序。 */
        @JsonIgnore
        private Integer sortOrder;

        @JsonIgnore
        @EqualsAndHashCode.Exclude
        private final Set<String> submitted = new HashSet<>();

        /** 默认规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认规格", editable = true, order = 60)
        private Boolean defaultSpec;

        /** 标记客户端显式提交的默认规格。 */
        public void setDefaultSpec(Boolean value) {
            submitted.add("defaultSpec");
            this.defaultSpec = value;
        }

        /** 规格单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格单价", editable = true, order = 61)
        private BigDecimal specPrice;

        /** 标记客户端显式提交的规格单价。 */
        public void setSpecPrice(BigDecimal value) {
            submitted.add("specPrice");
            this.specPrice = value;
        }

        /** 规格克重。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格克重", editable = true, order = 62)
        private BigDecimal specWeight;

        /** 标记客户端显式提交的规格克重。 */
        public void setSpecWeight(BigDecimal value) {
            submitted.add("specWeight");
            this.specWeight = value;
        }

        /** 长。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格长", editable = true, order = 63)
        private String specLength;

        /** 标记客户端显式提交的长。 */
        public void setSpecLength(String value) {
            submitted.add("specLength");
            this.specLength = value;
        }

        /** 宽。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格宽", editable = true, order = 64)
        private String specWidth;

        /** 标记客户端显式提交的宽。 */
        public void setSpecWidth(String value) {
            submitted.add("specWidth");
            this.specWidth = value;
        }

        /** 高。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格高", editable = true, order = 65)
        private String specHeight;

        /** 标记客户端显式提交的高。 */
        public void setSpecHeight(String value) {
            submitted.add("specHeight");
            this.specHeight = value;
        }

        /** 直径。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格直径", editable = true, order = 66)
        private String specDiameter;

        /** 标记客户端显式提交的直径。 */
        public void setSpecDiameter(String value) {
            submitted.add("specDiameter");
            this.specDiameter = value;
        }

        /** 厚度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格厚度", editable = true, order = 67)
        private String specThickness;

        /** 标记客户端显式提交的厚度。 */
        public void setSpecThickness(String value) {
            submitted.add("specThickness");
            this.specThickness = value;
        }

        /** 内径。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格内径", editable = true, order = 68)
        private String innerDiameter;

        /** 标记客户端显式提交的内径。 */
        public void setInnerDiameter(String value) {
            submitted.add("innerDiameter");
            this.innerDiameter = value;
        }

        /** 孔径。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格孔径", editable = true, order = 69)
        private String holeDiameter;

        /** 标记客户端显式提交的孔径。 */
        public void setHoleDiameter(String value) {
            submitted.add("holeDiameter");
            this.holeDiameter = value;
        }

        /** 织带孔。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格织带孔", editable = true, order = 70)
        private String webbingHole;

        /** 标记客户端显式提交的织带孔。 */
        public void setWebbingHole(String value) {
            submitted.add("webbingHole");
            this.webbingHole = value;
        }

        /** 规格日文名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格日文名", editable = true, order = 71)
        private String specNameJa;

        /** 标记客户端显式提交的规格日文名。 */
        public void setSpecNameJa(String value) {
            submitted.add("specNameJa");
            this.specNameJa = value;
        }
    }

    /** 物料详情按当前档案入口裁剪，款号快照另按实际来源逐行复核。 */
    @FieldResource(value = "materialItem", purpose = FieldResource.Purpose.OUTPUT,
            plain = {"name", "code", "id", "remark", "submitted", "sortOrder"})
    public static class SpecView extends Spec {}

    /** 多单位。 */
    @Data
    public static class Unit implements Identified {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;


        /** 辅助单位。 */
        @SerializeAsString
        private Long unitId;

        /** 采购单位基数。 */
        private BigDecimal purchaseQty;

        /** 辅助单位基数。 */
        private BigDecimal unitQty;

        /** 用途说明。 */
        private String remark;

        @JsonIgnore
        @EqualsAndHashCode.Exclude
        private final Set<String> submitted = new HashSet<>();

        /** 默认辅助单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认辅助单位", editable = true, order = 80)
        private Boolean defaultUnit;

        /** 标记客户端显式提交的默认辅助单位。 */
        public void setDefaultUnit(Boolean value) {
            submitted.add("defaultUnit");
            this.defaultUnit = value;
        }

        /** 整布重量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "整布重量", editable = true, order = 81)
        private BigDecimal clothWeight;

        /** 标记客户端显式提交的整布重量。 */
        public void setClothWeight(BigDecimal value) {
            submitted.add("clothWeight");
            this.clothWeight = value;
        }

        /** 空差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "空差", editable = true, order = 82)
        private BigDecimal spaceDiff;

        /** 标记客户端显式提交的空差。 */
        public void setSpaceDiff(BigDecimal value) {
            submitted.add("spaceDiff");
            this.spaceDiff = value;
        }

        /** 纸筒。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸筒", editable = true, order = 83)
        private BigDecimal paperPot;

        /** 标记客户端显式提交的纸筒。 */
        public void setPaperPot(BigDecimal value) {
            submitted.add("paperPot");
            this.paperPot = value;
        }
    }

    /** 物料详情按当前档案入口裁剪，款号快照另按实际来源逐行复核。 */
    @FieldResource(value = "materialItem", purpose = FieldResource.Purpose.OUTPUT,
            plain = {"unitId", "unitQty", "purchaseQty", "remark", "submitted"})
    public static class UnitView extends Unit {}

    /** 适用年份季节。 */
    @Data
    public static class Season implements Identified {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;


        /** 年份。 */
        @SerializeAsString
        private Long yearId;

        /** 季节。 */
        @SerializeAsString
        private Long seasonId;
    }
}
