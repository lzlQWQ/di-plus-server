package com.diluxue.diplus.boot.module.business.basic.contract.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 工厂产能计划业务记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_capacity", autoResultMap = true)
public class BasicCapacityEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;

    /** 建档部门。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long departmentId;

    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long factoryId;

    /** 生产线。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long lineId;

    /** 计划月份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate periodStart;

    /** 车工人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer peopleQty;

    /** 日工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal hours;

    /** 工作天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal days;

    /** 出勤率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal attendance;

    /** 效率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal efficiency;

    /** 单件标准分钟。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal smv;

    /** 计划件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal capacityQty;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 版本。 */
    @Version
    private Integer version;

    /** 已删除。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableLogic
    private Boolean deleted;
}
