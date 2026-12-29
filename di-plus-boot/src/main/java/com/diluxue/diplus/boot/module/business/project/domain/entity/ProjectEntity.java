package com.diluxue.diplus.boot.module.business.project.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 订单领域研发项目，类别由服务端入口决定。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper=true)
@TableName(value="order_project",autoResultMap=true)
public class ProjectEntity extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 业务入口。 */
    public String kind;
    /** 建档部门。 */
    public Long departmentId;
    /** 单号。 */
    public String number;
    /** 状态。 */
    public String status;
    /** 名称。 */
    public String name;
    /** 截止日期。 */
    public LocalDate dueDate;
    /** 负责人。 */
    public Long employeeId;
    /** 客户。 */
    public Long customerId;
    /** 项目附件。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long fileId;
    /** 备注。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String remark;
    /** 最近意见。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String opinion;
    /** 结果。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Boolean passed;
    /** 投标立项的特批依据。结果登记不覆盖，撤销立项审批时清除。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String specialReason;
    /** 原单未启用时保持既有归档条件。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Boolean closingRequired;
    /** 立项时填报的保证金。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal depositAmount;
    /** 全部中标行共同签订的合同。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String contractNo;
    /** 合同约定的交货日。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public LocalDate deliveryDate;
    /** 项目内追加凭据，原顺序固定，撤销保留记录。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    @TableField(typeHandler=JacksonTypeHandler.class)
    public List<DepositReturn> depositReturns;
    /** 文件以原主键存储，响应时重新校验访问权，日期按 ISO 日期保存。 */
    public record DepositReturn(BigDecimal amount,String returnDate,Long fileId,boolean reversed) {}
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 动态值由统一设计服务持久化。 */
    @TableField(exist=false)
    public Map<String,List<String>> extensions;
    /** 按已保存主键组装工作簿。 */
    @TableField(exist=false)
    public List<ProjectLineEntity> lines;
}
