package com.diluxue.diplus.boot.module.business.quality.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 每行是一份检验要求或一个 AQL 档位，发布后仅能新增版本。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("quality_plan")
public class QualityPlanEntity extends BaseEntity {
    /** 业务版本主键，独立于乐观锁。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 方案名称。 */
    @DataChangeLogFieldLabel("方案名称")
    private String name;
    /** 适用类型。 */
    @DataChangeLogFieldLabel("适用类型")
    private String kind;
    /** 生效日。 */
    @DataChangeLogFieldLabel("生效日")
    private LocalDate effectiveDate;
    /** 适用客户。 */
    @DataChangeLogFieldLabel("适用客户")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long customerId;
    /** 适用品牌。 */
    @DataChangeLogFieldLabel("适用品牌")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long brandId;
    /** 款号分类。 */
    @DataChangeLogFieldLabel("款号分类")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long categoryId;
    /** 物料分类。 */
    @DataChangeLogFieldLabel("物料分类")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long materialCategoryId;
    /** 起始数量。 */
    @DataChangeLogFieldLabel("起始数量")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal minQty;
    /** 截止数量。 */
    @DataChangeLogFieldLabel("截止数量")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal maxQty;
    /** 建议检验方式。 */
    @DataChangeLogFieldLabel("建议检验方式")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String inspectionMethod;
    /** 抽检率（%）。 */
    @DataChangeLogFieldLabel("抽检率（%）")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal inspectionRate;
    /** 定额抽检数。 */
    @DataChangeLogFieldLabel("定额抽检数")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal fixedQty;
    /** 疵点标准。 */
    @DataChangeLogFieldLabel("疵点标准")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String flawStandard;
    /** 排序号。 */
    @DataChangeLogFieldLabel("排序号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer sortOrder;
    /** 检验要求。 */
    @DataChangeLogFieldLabel("检验要求")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String requirement;
    /** 色差容限。 */
    @DataChangeLogFieldLabel("色差容限")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal tolerance;
    /** 抽样水平。 */
    @DataChangeLogFieldLabel("抽样水平")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String samplingLevel;
    /** 接收质量限。 */
    @DataChangeLogFieldLabel("接收质量限")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String qualityLevel;
    /** 批量起点。 */
    @DataChangeLogFieldLabel("批量起点")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer firstQty;
    /** 批量终点。 */
    @DataChangeLogFieldLabel("批量终点")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer lastQty;
    /** 应抽数量。 */
    @DataChangeLogFieldLabel("应抽数量")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer sampleQty;
    /** 接收上限。 */
    @DataChangeLogFieldLabel("接收上限")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer acceptLimit;
    /** 拒收下限。 */
    @DataChangeLogFieldLabel("拒收下限")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer rejectLimit;
    /** 发布状态。 */
    @DataChangeLogFieldLabel("发布状态")
    private Boolean published;
    /** 逻辑删除。 */
    @TableLogic
    private Integer deleted;
    /** 草稿乐观锁。 */
    @Version
    private Integer version;
}
