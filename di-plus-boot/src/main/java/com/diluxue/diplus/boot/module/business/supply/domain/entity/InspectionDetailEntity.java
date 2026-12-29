package com.diluxue.diplus.boot.module.business.supply.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 每张检验单独占一份明细，主单版本锁和明细版本锁在同一事务生效。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "supply_inspection_detail", autoResultMap = true)
public class InspectionDetailEntity extends BaseEntity {
    /** 存储主键，不提供按此主键对外查询的入口。 */
    @TableId
    private Long id;
    /** 父检验单。 */
    private Long inspectionId;
    /** 仅面料逐卷实测，不作为库存分卷动作。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Roll> rolls = List.of();
    /** 按录入顺序记录缺陷，图片必须属于父单。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Flaw> flaws = List.of();
    /** 理化实测，判定由服务端按保存的上下限计算。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<LabTest> tests = List.of();
    /** 独立乐观锁。 */
    @Version
    private Integer version;
    /** 删除标记。 */
    @TableLogic
    private Boolean deleted;

    /** 各组行键由服务端分配，动态值另表按行授权持久化，不随业务 JSON 落库。 */
    @Data
    public abstract static class Line implements DetailColumn {
        /** 跨单、跨组和重复键拒绝写入。 */
        private Long id;
        /** 只接收表单增量。详情按当前用户可见字段组装。 */
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /** 逐卷实测，保留原始录入精度。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    public static class Roll extends Line {
        /** 卷号。 */
        private String rollNo;
        /** 实测量。 */
        private String rollQuantity;
        /** 不合格量。 */
        private String rollRejected;
        /** 缸号。 */
        private String dyeLot;
        /** 色组。 */
        private String shade;
        /** 色差值 ΔE。 */
        private String deltaE;
        /** 供应商单位。 */
        private String supplierUnit;
        /** 卷换算率。 */
        private String rollRate;
        /** 供应商转物料方向。 */
        private String rateMode;
        /** 卷录入单位。 */
        private String inputUnit;
        /** 供应商实检量。 */
        private String supplierMeasured;
        /** 检验等级。 */
        private String inspectionLevel;
        /** 色光。 */
        private String colorLight;
        /** 中边差。 */
        private String edgeDifference;
        /** 头尾差。 */
        private String endDifference;
        /** 纬斜。 */
        private String skew;
        /** 手感。 */
        private String handFeel;

        /** 兼容早期逐卷记录，缺少的实测属性不根据当前配置倒填。 */
        public Roll(String rollNo, String rollQuantity, String rollRejected, String dyeLot, String shade, String deltaE) {
            this.rollNo = rollNo;
            this.rollQuantity = rollQuantity;
            this.rollRejected = rollRejected;
            this.dyeLot = dyeLot;
            this.shade = shade;
            this.deltaE = deltaE;
        }

        /** 历史逐卷记录不带分缸和色差数据。 */
        public Roll(String rollNo, String rollQuantity, String rollRejected) {
            this(rollNo, rollQuantity, rollRejected, null, null, null);
        }
    }

    /** 项目名称、单位、合格区间和实测值，保留录入精度。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    public static class LabTest extends Line {
        /** 选用的启用检验项目。手工和历史项目均不推断关联。 */
        private Long criterionId;
        /** 选择时的检验项目版本，和项目标识成对保存。 */
        private Integer criterionVersion;
        /** 项目。 */
        private String testName;
        /** 计量单位。 */
        private String testUnit;
        /** 合格下限。 */
        private String testMin;
        /** 合格上限。 */
        private String testMax;
        /** 实测值。 */
        private String testValue;
        /** 级别值域。 */
        private String levelValues;
        /** 合格级别。 */
        private String levelAccepted;
        /** 实测级别。 */
        private String levelActual;

        /** 数值项目继续沿用原有上下限。 */
        public LabTest(String testName, String testUnit, String testMin, String testMax, String testValue) {
            this.testName = testName;
            this.testUnit = testUnit;
            this.testMin = testMin;
            this.testMax = testMax;
            this.testValue = testValue;
        }
    }

    /** 缺陷分项，图片存本单文件主键串，不存路径。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Flaw extends Line {
        /** 所属卷号。 */
        private String flawRollNo;
        /** 缺陷名称。 */
        private String flawName;
        /** 位置。 */
        private String flawPosition;
        /** 扣分。 */
        private String flawPoints;
        /** 缺陷数量。 */
        private String flawQuantity;
        /** 已关联的本单图片。 */
        private String flawImages;
    }
}
