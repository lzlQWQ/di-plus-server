package com.diluxue.diplus.boot.module.business.order.custom.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** 定制单与生产通知。 */
@Getter
@Setter
@TableName(value = "order_custom", autoResultMap = true)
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
    /** 同一款色码的多条明细共用一份款号技术资料。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<Technical> technicalData;

    /** 仅保存款号、来源版本、原生技术字段和附件 ID，不保存外链、动态列或上传人。 */
    public record Technical(Long itemId, Integer version, List<ProductTechDTO.Measurement> measurements,
                            List<ProductTechDTO.Craft> crafts, List<ProductTechDTO.Operation> operations,
                            List<String> attachments) {}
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
