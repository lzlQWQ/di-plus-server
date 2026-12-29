package com.diluxue.diplus.boot.module.business.project.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 订单领域研发项目明细，稳定行键随单头授权。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper=true)
@TableName("order_project_line")
public class ProjectLineEntity extends BaseEntity implements DetailColumn {
    /** 仅在项目送检前复核权限后返回原单号。 */
    @TableField(exist=false)
    public String projectNumber;
    /** 仅返回可见且仍可用的报价物料名称。 */
    @TableField(exist=false)
    public String materialName;
    /** 主键。 */
    @TableId
    public Long id;
    /** 项目单据。 */
    public Long documentId;
    /** 明细顺序。 */
    public Integer seq;
    /** 款名。 */
    public String itemName;
    /** 款号。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long styleId;
    /** 颜色。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String color;
    /** 尺码。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String size;
    /** 件数。 */
    public Integer quantity;
    /** 报价用料。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long materialId;
    /** 单件用量。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal consumption;
    /** 材料单价。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 投标单价。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal bidPrice;
    /** 投标金额。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal amount;
    /** 要求。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String lineRemark;
    /** 关联单据。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long targetId;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 动态值由统一设计服务持久化。 */
    @TableField(exist=false)
    public Map<String,List<String>> rowExtensions;
}
