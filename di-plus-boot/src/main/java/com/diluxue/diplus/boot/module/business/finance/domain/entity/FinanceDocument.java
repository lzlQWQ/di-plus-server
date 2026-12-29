package com.diluxue.diplus.boot.module.business.finance.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.typehandler.BigDecimalJsonListTypeHandler;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 财务往来·应收应付单据，不直接对外序列化。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "finance_document", autoResultMap = true)
public class FinanceDocument extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 单号。 */
    public String number;
    /** 单据类别，见 {@link FinanceKind}。 */
    public String kind;
    /** 状态，见 {@link FinanceKind.Status}。 */
    public String status;
    /** 建档部门。 */
    public Long departmentId;
    /** 业务日期。 */
    @TableField("biz_date")
    public LocalDate date;
    /** 往来类型，见 {@link FinanceKind.Partner}。 */
    public String partnerType;
    /** 往来单位。 */
    public Long partnerId;
    /** 币种。 */
    public Long currencyId;
    /** 同一币种跨期间归集编码。 */
    public String currencyCode;
    /** 汇率。 */
    public BigDecimal exchangeRate;
    /** 收款账户。 */
    public Long accountId;
    /** 收款参考号。 */
    public String receiptNo;
    /** 从待预收池生成时绑定的销售订单，人工预收保留空值。 */
    public Long advanceSalesId;
    /** 客户合同号，外部编号保留前导零。 */
    public String contractNo;
    /** 面料采购单。 */
    public Long fabricPurchaseId;
    /** 辅料采购单。 */
    public Long accessoryPurchaseId;
    /** 外协加工单。 */
    public Long processId;
    /** 外协入库单。 */
    public Long processInId;
    /** 异常凭据图片一。 */
    @TableField("image_file_id_1")
    public Long imageFileId1;
    /** 异常凭据图片二。 */
    @TableField("image_file_id_2")
    public Long imageFileId2;
    /** 对账单完成结算后方可参与收付款或核销。 */
    public Boolean settled;
    /** 备注。 */
    public String remark;
    /** 原币合计。 */
    public BigDecimal totalAmount;
    /** 本币合计。 */
    public BigDecimal baseAmount;
    /** 审核时间。 */
    public LocalDateTime approveTime;
    /** 过账时间。 */
    public LocalDateTime postTime;
    /** 冲销时间。 */
    public LocalDateTime reverseTime;
    /** 提交时间。 */
    public LocalDateTime submitTime;
    /** 财审时间。 */
    public LocalDateTime financeApproveTime;
    /** 主管审批时间。 */
    public LocalDateTime managerApproveTime;
    /** 出纳复核时间。 */
    public LocalDateTime cashierApproveTime;
    /** 发票号码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String invoiceNo;
    /** 发票金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public BigDecimal invoiceAmount;
    /** 仅一单多票时保存有序金额。单票与历史票号不按分隔符推断。 */
    @TableField(typeHandler = BigDecimalJsonListTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<BigDecimal> invoiceAmounts;
    /** 发票审核时间。 */
    public LocalDateTime invoiceApproveTime;
    /** 付款到期日。 */
    public LocalDate dueDate;
    /** 由建单入口决定，历史单与原采购自动审批单保留原流程。 */
    public Boolean reviewRequired;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 动态值由页面设计模块按当前权限读取。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
    /** 仅供明细工作簿绑定，必须经过原单范围和行组权限检查。 */
    @TableField(exist = false)
    public List<FinanceLine> lines;
}
