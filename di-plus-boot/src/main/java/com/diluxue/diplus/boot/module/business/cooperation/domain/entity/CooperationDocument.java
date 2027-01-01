package com.diluxue.diplus.boot.module.business.cooperation.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Fee;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 外协单据，只在业务服务内处理，输出前须裁剪业务字段与关联资料。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("cooperation_document")
public class CooperationDocument extends BaseEntity implements PageDesignService.Row {
    /** 业务审核时复核本单凭图，有权详情显示预览。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long receiptImage;
    /** 成品入库指定联动销售客户。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long customerId;
    /** 财审后须先独立撤销财审才能冲销。 */
    public Boolean financeApproved;
    /** 本轮过账预分配的销售单主键，冲销后释放关联。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long receiptSaleId;
    /** 自动流程结束时的版本，人工改动后禁止静默撤单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Integer receiptSaleVersion;
    /** 主键。 */
    @TableId
    public Long id;
    /** 外协单号。 */
    public String number;
    /** 单据类别，使用 {@link CooperationKind} 的枚举名。 */
    public String kind;
    /** 审批及过账状态，作废与删除分别记录。 */
    public String status;
    /** 建档部门。 */
    public Long departmentId;
    /** 业务日期。 */
    @TableField(value = "biz_date")
    public LocalDate date;
    /** 交货日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate dueDate;
    /** 仅样品订单专用转单写入的来源主键，不作为生产订单或一般外协来源。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long sampleOrderId;
    /** 转单时样品订单的版本，后续财审或登记送厂不重写。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Integer sampleOrderVersion;
    /** 来源单据。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceId;
    /** 外协入库过账时的整件外发标志。旧单未记录，冲销须保留原值供反结案核对。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Boolean wholeOutsourceAtPost;
    /** 自动转单的审核触发单，仅用于业务追踪与撤销保护。来源额度仍由 sourceId 控制。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long autoTriggerId;
    /** 供应商。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long supplierId;
    /** 加工厂。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long factoryId;
    /** 外发工序。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long processId;
    /** 生产订单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long productionId;
    /** 可选制单，历史生产单及手工外协保持为空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long mpsId;
    /** 跟单员。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long employeeId;
    /** 合同条款。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long contractId;
    /** 出入库仓库。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long warehouseId;
    /** 其他费用。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal extraFee;
    /** 只汇总 OUTPUT 行，排除加工用料。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal totalQuantity;
    /** 单据合计金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal totalAmount;
    /** 单据备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 乐观锁版本，更新时须与当前记录一致。 */
    @Version
    public Integer version;
    /** 逻辑删除标志，历史行仍保留。 */
    @TableLogic
    public Boolean deleted;
    /** 仅供明细动态列工作簿定位当前单据下已授权的行。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<CooperationLine> lines;
    /** 仅在已审调整工作簿装填生效行，不将申请快照写入原单。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Craft> adjustmentCrafts;
    /** 合同费用明细工作簿只装载已授权的稳定行键。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<Fee> adjustmentFees;
    /** 付款分期的稳定行键，与原单明细隔离。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Installment> adjustmentTerms;
    /** 经页面设计服务校验的扩展值，不写入业务表及日志。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
}
