package com.diluxue.diplus.boot.module.business.order.custom.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** 定制单与生产通知。 */
@Getter
@Setter
@TableName("order_custom")
public class CustomOrder extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 单号。 */
    public String number;
    /** 单据类别。 */
    public String kind;
    /** 状态。 */
    public String status;
    /** 建档部门。 */
    public Long departmentId;
    /** 客户。 */
    public Long customerId;
    /** 交货日期。 */
    public LocalDate dueDate;
    /** 来源销售单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long salesId;
    /** 定制要求。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 由页面设计服务按授权独立保存。 */
    @TableField(exist = false)
    public Map<String,List<String>> extensions;
    /** 仅供工作簿原单复核。 */
    @TableField(exist = false)
    public List<CustomOrderLine> lines;
}
