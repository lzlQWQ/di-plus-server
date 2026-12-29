package com.diluxue.diplus.boot.module.business.workpay.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 工票计件与工时，仅用于事务处理，日志和响应走独立投影。 */
@Data
@EqualsAndHashCode(callSuper=true)
@TableName("workpay_item")
public class WorkpayItemEntity extends BaseEntity implements DetailColumn {
    /** 内部持久化主键。 */
    @TableId
    public Long id;
    /** 所属工资单。 */
    public Long sheetId;
    /** 工资来源，见 {@link com.diluxue.diplus.boot.module.business.workpay.service.WorkpayKind}。 */
    public String kind;
    /** 来源工票。 */
    public Long sourceId;
    /** 未作废的独占计件来源。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long activeSourceId;
    /** 已授权的工票号快照。 */
    public String sourceNumber;
    /** 工序名称。 */
    public String processName;
    /** 件数或工时。 */
    public BigDecimal quantity;
    /** 核准单价。 */
    public BigDecimal price;
    /** 计件金额。 */
    public BigDecimal itemAmount;
    /** 同一单据内所有修改服从原版本。 */
    @Version
    public Integer version;
    /** 原单作废后仍供历史查询。 */
    @TableLogic
    public Boolean deleted;
    /** 动态列随实际工票主键保存。 */
    @TableField(exist=false)
    public Map<String,List<String>> rowExtensions;
}
