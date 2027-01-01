package com.diluxue.diplus.boot.module.business.schedule.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 生产排产的产线日设置。工作日优先，休假日不因配置容量而自动开工。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("supply_schedule_capacity")
public class ScheduleCapacityEntity extends BaseEntity {
    /** 配置主键。 */
    @TableId
    private Long id;
    /** 已复核可见的加工厂。 */
    private Long factoryId;
    /** 加工厂下属生产线。 */
    private Long lineId;
    /** 唯一性按产线和自然日判断。 */
    private LocalDate bizDate;
    /** 当日最大排产件数。 */
    private BigDecimal capacity;
    /** 已配置的当日出勤人数，零表示停工。 */
    private Integer workers;
    /** 每人当日工作小时数。 */
    private BigDecimal shiftHours;
    /** 产线采用的每件标准分钟数。 */
    private BigDecimal minutesPerPiece;
    /** 仅绑定已复核的班组日人力。手工修改必须写回空值以解除来源。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceCapacityId;
    /** 绑定班组刷新时保存的正班人时。旧记录和手工修改后均为空。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal regularPersonHours;
    /** 与正班人时同次保存的加班人时。零为实际零加班，空为未记录。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal extraPersonHours;
    /** 并发修改以客户端读到的版本作为前提。 */
    @Version
    private Integer version;
}
