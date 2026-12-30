package com.diluxue.diplus.boot.module.business.material.development.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.time.LocalDate;
import java.util.List;
import lombok.EqualsAndHashCode;

/**
 * 按部门和建单人授权的面料开发单。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_development")
public class DevelopmentEntity extends BaseEntity {
    /** 开发单主键。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 建单部门。 */
    @SerializeAsString
    private Long departmentId;
    /** 开发面料。 */
    @DataChangeLogFieldLabel("开发面料")
    private String name;
    /** 开单日期。 */
    @DataChangeLogFieldLabel("开单日期")
    private LocalDate fillDate;
    /** 关联面料。 */
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("关联面料")
    private Long materialId;
    /** 材质成分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("材质成分")
    private String composition;
    /** 规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("规格")
    private String spec;
    /** 纱支。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("纱支")
    private String yarnCount;
    /** 密度。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("密度")
    private String density;
    /** 克重说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("克重说明")
    private String weight;
    /** 工艺要求。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("工艺要求")
    private String technique;
    /** 开发需求。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("开发需求")
    private String demand;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("备注")
    private String remark;
    /** 开发单号。 */
    @DataChangeLogFieldLabel("开发单号")
    private String number;
    /** 状态。 */
    @DataChangeLogFieldLabel("状态")
    private String status;
    /** 更新时由乐观锁自动递增。 */
    @Version
    private Integer version;
    /** 当前写事务按权限锁定的原始明细，不能由外部表单赋值。 */
    @TableField(exist = false)
    @EqualsAndHashCode.Exclude
    private List<DevelopmentLineEntity> lockedLines;
}
