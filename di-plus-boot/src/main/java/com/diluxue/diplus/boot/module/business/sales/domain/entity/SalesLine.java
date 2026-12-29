package com.diluxue.diplus.boot.module.business.sales.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** 销售订单明细。仅持久化业务原值，提交后单独保存扩展。 */
@Getter
@Setter
@TableName(value = "sales_order_line", autoResultMap = true)
public class SalesLine extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 销售订单。 */
    public Long orderId;
    /** 行序。 */
    public Integer seq;
    /** 款色码规格。 */
    public Long skuId;
    /** PO。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String po;
    /** 订单数量。 */
    public BigDecimal quantity;
    /** 销售单价。 */
    public BigDecimal price;
    /** 明细金额。 */
    public BigDecimal amount;
    /** 明细备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String lineRemark;
    /** 提交后按真实款号审核的标记。 */
    public Boolean styleApproved;
    /** 财审按真实款号分批办理，最后一款完成时同步单头。 */
    public Boolean styleFinanceApproved;
    /** 关闭未配余量。关联配货是否转调拨由公司配置决定。 */
    public Boolean lineClosed;
    /** 仅内部恢复操作读取本次关闭产生的调拨。跨单引用按原单据权限重新验证。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = LongJsonListTypeHandler.class, updateStrategy = FieldStrategy.ALWAYS)
    public List<Long> closeTransferIds;
    /** 本行未分配给销售出库装箱的预发件码。空数组表示已领完或已作废，外部不能直接赋值。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class, updateStrategy = FieldStrategy.NOT_NULL)
    public List<String> pendingPieceCodes;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 不写入关系表的自定义字段。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
