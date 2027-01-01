package com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工位方案，按制单、方案类型及归属唯一。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("workstation_plan")
public class WorkstationPlanEntity extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    private Long id;
    /** 建档部门。 */
    private Long departmentId;
    /** 方案单号。 */
    private String number;
    /** 生产制单主键。 */
    private Long mpsId;
    /** 方案类型，见 WorkstationMode。 */
    private String mode;
    /** 生产班组。 */
    private Long teamId;
    /** 设备组。 */
    private Long groupId;
    /** 状态，见 WorkstationStatus。 */
    private String status;
    /** 生效审核时间。 */
    private LocalDateTime approvedTime;
    /** 备注。 */
    private String remark;
    /** 乐观锁版本。 */
    @Version
    private Integer version;
    /** 动态值独立保存，不进入普通属性的日志或复制结果。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 供明细必填校验使用，不写入主表列。 */
    @TableField(exist = false)
    private List<WorkstationLineEntity> lines;
}
