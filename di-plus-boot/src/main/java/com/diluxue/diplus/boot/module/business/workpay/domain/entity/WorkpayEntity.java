package com.diluxue.diplus.boot.module.business.workpay.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 员工月工资，仅用于事务处理，日志和响应走独立投影。 */
@Data
@EqualsAndHashCode(callSuper=true)
@TableName("workpay_sheet")
public class WorkpayEntity extends BaseEntity implements PageDesignService.Row {
    /** 内部持久化主键。 */
    @TableId
    public Long id;
    /** 工资单号。 */
    public String number;
    /** 工资建档部门。 */
    public Long departmentId;
    /** 工资归属。 */
    public Long employeeId;
    /** 工资月份。 */
    public String month;
    /** 单据状态，见 {@link com.diluxue.diplus.boot.module.business.workpay.service.WorkpayStatus}。 */
    public String status;
    /** 计入绩效。 */
    public Boolean includeReward;
    /** 备注。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String remark;
    /** 工票小计。 */
    public BigDecimal baseAmount;
    /** 绩效金额。 */
    public BigDecimal reward;
    /** 应结金额。 */
    public BigDecimal amount;
    /** 同一单据内所有修改服从原版本。 */
    @Version
    public Integer version;
    /** 原单作废后仍供历史查询。 */
    @TableLogic
    public Boolean deleted;
    /** 单据明细工作簿绑定，不直接作为响应。 */
    @TableField(exist=false)
    public List<WorkpayItemEntity> items;
    /** 主记录设计字段由通用服务隔离读写。 */
    @TableField(exist=false)
    public Map<String,List<String>> extensions;
}
