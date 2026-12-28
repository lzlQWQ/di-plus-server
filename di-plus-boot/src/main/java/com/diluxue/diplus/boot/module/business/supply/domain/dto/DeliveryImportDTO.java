package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Excel 原始行仅接受业务文本。关联主键在服务端按当前权限反查。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
public class DeliveryImportDTO {
    @Schema(description = "送货日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "送货日期不能为空")
    @Size(max = 10, message = "送货日期超过 10 个字符")
    private String bizDate;

    @Schema(description = "采购单号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "采购单号不能为空")
    @Size(max = 100, message = "采购单号超过 100 个字符")
    private String purchaseNo;

    @Schema(description = "采购行号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "采购行号不能为空")
    @Size(max = 9, message = "采购行号超过 9 个字符")
    private String lineNo;

    @Schema(description = "批次")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "批次不能为空")
    @Size(max = 200, message = "批次超过 200 个字符")
    private String batch;

    @Schema(description = "送货数量")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "送货数量不能为空")
    @Size(max = 25, message = "送货数量超过 25 个字符")
    private String quantity;

    @Schema(description = "卷号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, message = "卷号超过 64 个字符")
    private String rollNumber;

    @Schema(description = "供应商送货单号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "供应商送货单号超过 200 个字符")
    private String supplierNo;

    @Schema(description = "预计到货日")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 10, message = "预计到货日超过 10 个字符")
    private String dueDate;

    @Schema(description = "毛重")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 25, message = "毛重超过 25 个字符")
    private String grossWeight;

    @Schema(description = "净重")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 25, message = "净重超过 25 个字符")
    private String netWeight;

    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 1000, message = "备注超过 1000 个字符")
    private String remark;

    @Schema(description = "动态字段")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32767, message = "动态字段超过 32767 个字符")
    private String extensions;
}
