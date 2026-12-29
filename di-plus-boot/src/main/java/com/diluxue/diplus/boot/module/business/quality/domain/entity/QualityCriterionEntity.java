package com.diluxue.diplus.boot.module.business.quality.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 检验分类、项目、值域及工艺检验关系，每一项独立维护。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "quality_criterion", autoResultMap = true)
public class QualityCriterionEntity extends BaseEntity {
    /** 参数主键。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 类型。 */
    @DataChangeLogFieldLabel("类型")
    private String kind;
    /** 所属上级。 */
    @DataChangeLogFieldLabel("所属上级")
    @SerializeAsString
    private Long parentId;
    /** 仅检验内容和不良定义可共享多个同级上级，不包含主上级。 */
    @DataChangeLogFieldLabel("其他上级")
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    private List<Long> extraParentIds;
    /** 名称。 */
    @DataChangeLogFieldLabel("名称")
    private String name;
    /** 英文名称。 */
    @DataChangeLogFieldLabel("英文名称")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String nameEn;
    /** 顺序。 */
    @DataChangeLogFieldLabel("顺序")
    private Integer sortOrder;
    /** 合格级别。 */
    @DataChangeLogFieldLabel("合格级别")
    private Boolean accepted;
    /** 默认物测类别，见 {@link PhysicalType}。 */
    @DataChangeLogFieldLabel("默认物测类别")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String physicalType;
    /** 物测下限，含端点。 */
    @DataChangeLogFieldLabel("物测下限")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal physicalMin;
    /** 物测上限，含端点。 */
    @DataChangeLogFieldLabel("物测上限")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal physicalMax;
    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 停用。 */
    @DataChangeLogFieldLabel("停用")
    private Boolean disabledFlag;
    /** 逻辑删除。 */
    @TableLogic
    private Integer deleted;
    /** 乐观锁。 */
    @Version
    private Integer version;
}
