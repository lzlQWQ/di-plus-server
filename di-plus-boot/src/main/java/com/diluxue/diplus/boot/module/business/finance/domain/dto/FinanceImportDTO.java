package com.diluxue.diplus.boot.module.business.finance.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/**
 * 财务整单导入原文。金额和关联标签均保持字符串，避免纠错时改变原值。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
@Slf4j
public class FinanceImportDTO {
    /** 分组号仅用于合并同一文件内的行。 */
    @Size(max = 100, message = "分组号过长")
    private String groupKey;

    /** 开单日期。 */
    @NotBlank(message = "开单日期必填")
    @Size(max = 10, message = "开单日期过长")
    private String date;

    /** 往来类型，接受 {@link FinanceKind.Partner} 的中文名或代码。 */
    @NotBlank(message = "往来类型必填")
    @Size(max = 20, message = "往来类型过长")
    private String partnerType;

    /** 往来对象使用可见档案标签，不接受系统主键。 */
    @NotBlank(message = "往来对象必填")
    @Size(max = 1000, message = "往来对象过长")
    private String partnerId;

    /** 币种使用可见档案标签，不接受系统主键。 */
    @NotBlank(message = "币种必填")
    @Size(max = 1000, message = "币种过长")
    private String currencyId;

    /** 汇率。 */
    @NotBlank(message = "汇率必填")
    @Size(max = 30, message = "汇率过长")
    private String exchangeRate;

    /** 收付账户使用可见档案标签，不接受系统主键。 */
    @Size(max = 1000, message = "收付账户过长")
    private String accountId;

    /** 收付参考号。 */
    @Size(max = 80, message = "收付参考号过长")
    private String receiptNo;

    /** 面料采购单，按可见单号或文件名唯一匹配。 */
    @Size(max = 100)
    private String fabricPurchaseId;
    /** 辅料采购单，按可见单号或文件名唯一匹配。 */
    @Size(max = 100)
    private String accessoryPurchaseId;
    /** 外协加工单，按可见单号或文件名唯一匹配。 */
    @Size(max = 100)
    private String processId;
    /** 外协入库单，按可见单号或文件名唯一匹配。 */
    @Size(max = 100)
    private String processInId;
    /** 异常凭据图片一，按可见单号或文件名唯一匹配。 */
    @Size(max = 100)
    private String imageFileId1;
    /** 异常凭据图片二，按可见单号或文件名唯一匹配。 */
    @Size(max = 100)
    private String imageFileId2;
    /** 备注。 */
    @Size(max = 500, message = "备注过长")
    private String remark;

    /** 单头动态字段。 */
    @Size(max = 32767, message = "单头动态字段过长")
    private String extensions;

    /** 凭证科目使用可见档案标签，不接受系统主键。 */
    @NotBlank(message = "凭证科目必填")
    @Size(max = 1000, message = "凭证科目过长")
    private String subjectId;

    /** 来源类别，不允许从文本推断单据方向。 */
    @Size(max = 32, message = "来源类型过长")
    private String sourceType;
    /** 来源单号及行序。 */
    @Size(max = 100, message = "来源编号过长")
    private String sourceId;

    /** 明细金额。 */
    @Schema(description = "非零原币金额，异常费用负数调减应付，预收款只允许正数。")
    @NotBlank(message = "明细金额必填")
    @Size(max = 30, message = "明细金额过长")
    private String amount;

    /** 原因。 */
    @Schema(description = "异常费用和调账单逐行必填。")
    @Size(max = 500, message = "原因过长")
    private String reason;

    /** 明细动态字段。 */
    @Size(max = 32767, message = "明细动态字段过长")
    private String rowExtensions;

    /** 执行流程：捕获模板外的 JSON 属性 -> 拒绝修改主键、单号、状态和归属。 */
    @JsonAnySetter
    public void rejectUnknown(String key, Object value) {
        // 避免把未经校验的输入写入日志。
        log.error("财务导入 - 拒绝模板外属性, type: {}", "纠错");
        throw new IllegalArgumentException("导入字段未在模板中登记");
    }
}
