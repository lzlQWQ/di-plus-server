package com.diluxue.diplus.boot.module.business.cutting.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.cutting.constant.CuttingState;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * 裁剪计划。通过主单锁串行处理工票状态变化。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("cutting_plan")
public class CuttingEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 裁剪计划号。 */
    @DataChangeLogFieldLabel("裁剪计划号")
    private String number;
    /** 建单部门。 */
    @DataChangeLogFieldLabel("建单部门")
    @SerializeAsString
    private Long departmentId;
    /** 生产制单。 */
    @DataChangeLogFieldLabel("生产制单")
    @SerializeAsString
    private Long mpsId;
    /** 制单配码行。 */
    @DataChangeLogFieldLabel("制单配码行")
    @SerializeAsString
    private Long mpsLineId;
    /** 来源排产。 */
    @DataChangeLogFieldLabel("来源排产")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long scheduleId;
    /** 制单号。 */
    @DataChangeLogFieldLabel("制单号")
    private String mpsNumber;
    /** 排产单号。 */
    @DataChangeLogFieldLabel("排产单号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String scheduleNumber;
    /** 款号。 */
    @DataChangeLogFieldLabel("款号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String itemCode;
    /** 颜色。 */
    @DataChangeLogFieldLabel("颜色")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String color;
    /** 尺码。 */
    @DataChangeLogFieldLabel("尺码")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sizeName;
    /** 计划裁剪日。 */
    @DataChangeLogFieldLabel("计划裁剪日")
    private LocalDate cutDate;
    /** 计划件数。 */
    @DataChangeLogFieldLabel("计划件数")
    private Integer quantity;
    /** 手工确认实裁，不从计划赋值。 */
    @DataChangeLogFieldLabel("实裁件数")
    private Integer actualQty;
    /** 累计超过下达件数时归属本次的增量。 */
    @DataChangeLogFieldLabel("超裁件数")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer excessQty;
    /** 同一配码行先进后撤，避免后续已确认增量失效。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer approvalSeq;
    /** 唛架号。 */
    @DataChangeLogFieldLabel("唛架号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String marker;
    /** 唛架长度（米）。 */
    @DataChangeLogFieldLabel("唛架长度（米）")
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal markerLength;
    /** 拉布层数。 */
    @DataChangeLogFieldLabel("拉布层数")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer layers;
    /** 每层件数。 */
    @DataChangeLogFieldLabel("每层件数")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer ratio;
    /** 每扎件数。 */
    @DataChangeLogFieldLabel("每扎件数")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer bundleSize;
    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 计划状态，见 {@link CuttingState}。 */
    @DataChangeLogFieldLabel("计划状态")
    private String status;
    /** 松布责任人的临时校验值，真实明细存放在 cutting_crew。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private transient List<String> loosenEmployeeIds;
    /** 拉布责任人的临时校验值，真实明细存放在 cutting_crew。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private transient List<String> spreadEmployeeIds;
    /** 裁剪责任人的临时校验值，真实明细存放在 cutting_crew。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private transient List<String> cutEmployeeIds;
    /** 绑菲责任人的临时校验值，真实明细存放在 cutting_crew。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private transient List<String> bindEmployeeIds;
    /** 并发版本。 */
    @DataChangeLogFieldLabel("工票及计划版本")
    @Version
    private Integer version;
}
