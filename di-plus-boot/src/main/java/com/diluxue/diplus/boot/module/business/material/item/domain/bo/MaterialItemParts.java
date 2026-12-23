package com.diluxue.diplus.boot.module.business.material.item.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import lombok.Data;

/** 面辅料独占的有序值列表。关联键、行序与审计字段均由主档维护。 */
public final class MaterialItemParts {
    private MaterialItemParts() {}

    /** 成分明细。 */
    @Data
    public static class Element {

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
    public static class Attribute {

        /** 属性名称。 */
        private String name;

        /** 属性值。 */
        private String valueText;
    }

    /** 风险评估。 */
    @Data
    public static class Risk {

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
    public static class Spec {

        /** 规格名称。 */
        private String name;

        /** 规格编码。 */
        private String code;

        /** 规格说明。 */
        private String remark;
    }

    /** 多单位。 */
    @Data
    public static class Unit {

        /** 辅助单位。 */
        @SerializeAsString
        private Long unitId;

        /** 采购单位基数。 */
        private BigDecimal purchaseQty;

        /** 辅助单位基数。 */
        private BigDecimal unitQty;

        /** 用途说明。 */
        private String remark;
    }

    /** 适用年份季节。 */
    @Data
    public static class Season {

        /** 年份。 */
        @SerializeAsString
        private Long yearId;

        /** 季节。 */
        @SerializeAsString
        private Long seasonId;
    }
}
