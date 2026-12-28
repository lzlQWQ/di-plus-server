package com.diluxue.diplus.boot.module.business.mps.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** 制单工序。 */
@Getter
@Setter
@TableName(value = "mps_step", autoResultMap = true)
public class MpsStep extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 制单。 */
    public Long orderId;
    /** 工序。 */
    public Long operationId;
    /** 行号。 */
    public Integer seq;
    /** 工序编码。 */
    public String operationCode;
    /** 工序名称。 */
    public String operationName;
    /** 工时。 */
    public BigDecimal workHours;
    /** 工价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 工序备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String stepRemark;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 动态列以制单工序行主键关联，由页面设计服务独立存储。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
