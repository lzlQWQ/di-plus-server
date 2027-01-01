package com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工位明细，仅用真实的制单工序主键和对应类别资源。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("workstation_line")
public class WorkstationLineEntity extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    private Long id;
    /** 工位方案主键。 */
    private Long planId;
    /** 显示顺序。 */
    private Integer seq;
    /** 制单工序主键。 */
    private Long stepId;
    /** 业务员工主键。 */
    private Long employeeId;
    /** 机台主键。 */
    private Long equipmentId;
    /** 本制单借调。 */
    private Boolean borrowed;
    /** 分配时员工所属班组。 */
    private Long homeTeamId;
    /** 方案工位编号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String stationNo;
    /** 分配说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String lineRemark;
    /** 乐观锁版本。 */
    @Version
    private Integer version;
    /** 动态值独立保存，不进入普通属性的日志或复制结果。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;
    /** 已移除的行仍可追溯到历史派工。 */
    @TableLogic
    private Boolean deleted;
}
