package com.diluxue.diplus.boot.module.business.mps.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** 制单工序。 */
@Getter
@Setter
@TableName(value = "mps_step", autoResultMap = true)
public class MpsStep extends BaseEntity {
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
}
