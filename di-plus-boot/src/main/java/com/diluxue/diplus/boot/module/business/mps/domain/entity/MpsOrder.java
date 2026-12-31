package com.diluxue.diplus.boot.module.business.mps.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.time.LocalDate;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import java.util.Map;

/** 生产制单。 */
@Getter
@Setter
@TableName(value = "mps_order", autoResultMap = true)
public class MpsOrder extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 单号。 */
    public String number;
    /** 状态。 */
    public String status;
    /** 建档部门。 */
    public Long departmentId;
    /** 生产订单。 */
    public Long productionId;
    /** 来源版本。 */
    public Integer productionVersion;
    /** 开单日期。 */
    @TableField("biz_date")
    public LocalDate date;
    /** 交期。 */
    public LocalDate dueDate;
    /** 总件数。 */
    public BigDecimal totalQuantity;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 生产要求。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String productionRemark;
    /** 包装要求。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String packingRemark;
    /** 下达时的生产资料。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    public MpsData productionData;
    /** 拆单子款，普通制单为空。 */
    public Long splitItemId;
    /** 下达时对应的套装组成行。 */
    public Long splitPartId;
    /** 反建订单时的客户，和外部单号共同防重，不供外部编辑和展示。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long reverseCustomerId;
    /** 已使用的制单原始凭据，同一客户不得再次反建，即使后续已撤销。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String reverseSourceNo;
    /** 仅供生产订单撤销结案精确定位本次联动单据，不能由用户指定。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Boolean closedByProduction;
    /** 只由独立开裁动作变更，结案与撤销结案保留原值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Boolean cutAllowedFlag;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 扩展值在动态字段服务中存储。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
    /** 明细工作簿从已授权单据读取稳定行键，不参与单头写入或审计原文。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<MpsLine> lines;
    /** 仅为工序工作簿加载，单头持久化与操作日志不包含工序原文。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<MpsStep> steps;
}
