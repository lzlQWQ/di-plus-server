package com.diluxue.diplus.boot.module.business.product.pattern.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 独立版次及工艺库共用表结构，来源和类别由服务端确定。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@TableName(value = "product_pattern", autoResultMap = true)
@EqualsAndHashCode(callSuper = true)
public class ProductPatternEntity extends BaseEntity {
    /** 独立单据键。 */
    @TableId
    private Long id;
    /** 单据类别由业务入口固定。 */
    private String kind;
    /** 创建部门。 */
    private Long departmentId;
    /** 乐观锁。 */
    @Version
    private Integer version;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
    /** 名称。 */
    @DataChangeLogFieldLabel("名称")
    private String name;
    /** 分类。 */
    @DataChangeLogFieldLabel("分类")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String category;
    /** 说明。 */
    @DataChangeLogFieldLabel("说明")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 工艺动作。 */
    @DataChangeLogFieldLabel("工艺动作")
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Line> actions;
    /** 关联款号。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("关联款号")
    private Long itemId;
    /** 版号。 */
    @DataChangeLogFieldLabel("版号")
    private String patternCode;
    /** 版次。 */
    @DataChangeLogFieldLabel("版次")
    private String revision;
    /** 版型。 */
    @DataChangeLogFieldLabel("版型")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String shape;
    /** 样板文件。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("样板文件")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long paperId;
    /** 部位尺码比例。 */
    @DataChangeLogFieldLabel("部位尺码比例")
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Line> sizes;
    /** 仅在版单审计读取时装配有效尺码比。历史页面仍只返回时间和动作。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("尺码比")
    private List<ProductPatternRatioEntity.Value> ratioDetails;
    /** 单号。 */
    @DataChangeLogFieldLabel("单号")
    private String number;
    /** 审核状态。 */
    @DataChangeLogFieldLabel("审核状态")
    private Boolean approved;
    /** 标准工时（秒）。 */
    @DataChangeLogFieldLabel("标准工时（秒）")
    private BigDecimal totalSeconds;
    /** 工价合计。 */
    @DataChangeLogFieldLabel("工价合计")
    private BigDecimal totalPrice;
    /** 工时审核状态。 */
    @DataChangeLogFieldLabel("工时审核状态")
    private Boolean ieApproved;
    /** 来源工艺库。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("来源工艺库")
    private Long bankId;

    /** 主表 JSON 内的稳定行，动态列仅在接口投影与保存时存在。 */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Line implements DetailColumn {
        /** 行主键。 */
        @SerializeAsString
        private Long id;
        /** 动态列不写主表 JSON。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 工时复制时的直接来源版单，仅留在主记录 JSON 内，禁止作为展示字段或新单输入。 */
        @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Schema(hidden = true)
        private Long originPatternId;
        /** 复制时核过的来源版单版本，后续调整原单不自动重算。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Schema(hidden = true)
        private Integer originPatternVersion;
        /** 来源动作键。再次从其他版单复制时记录直接来源，不透传来源链。 */
        @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Schema(hidden = true)
        private Long originLineId;
        /** 工序序号。 */
        private String sequence;
        /** 工艺节点。 */
        private String node;
        /** 同单同名工艺节点一起审核。历史未记录审核标记时为未审。 */
        private Boolean nodeApproved;
        /** 工序说明。 */
        private String operation;
        /** 动作。 */
        private String motion;
        /** 动作频次。 */
        private BigDecimal frequency;
        /** 单次秒数。 */
        private BigDecimal seconds;
        /** 基准费率。 */
        private BigDecimal rate;
        /** 费率单位。 */
        private String rateUnit;
        /** 尺码。 */
        private String sizeName;
        /** 部位。 */
        private String partName;
        /** 尺寸（厘米）。 */
        private BigDecimal measurement;
        /** 版型比例。 */
        private BigDecimal ratio;
        /** 动作标准秒数。 */
        private BigDecimal standardSeconds;
        /** 动作工价。 */
        private BigDecimal price;
    }
}
