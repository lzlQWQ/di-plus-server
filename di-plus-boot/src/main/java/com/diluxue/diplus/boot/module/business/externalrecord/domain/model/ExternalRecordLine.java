package com.diluxue.diplus.boot.module.business.externalrecord.domain.model;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 外部已办记录的项目行，按固定类型入库。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
public class ExternalRecordLine {

    /** 空串由必填校验单独提示，避免同时返回格式错误。 */
    public static final String KEY = "[^\\p{Z}\\p{C}]*";

    /** 只接收单行文本，不接受控制字符或不可见格式字符。 */
    public static final String TEXT = "[^\\p{C}]*";

    /** 来源行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "来源行号不能为空")
    @Size(max = 60, message = "来源行号最多 60 个字符")
    @Pattern(regexp = KEY, message = "来源行号不能含空格或不可见字符")
    private String lineNo;

    /** 项目编码或款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "项目编码或款号不能为空")
    @Size(max = 100, message = "项目编码或款号最多 100 个字符")
    @Pattern(regexp = TEXT, message = "项目编码或款号不能含换行或控制字符")
    private String itemCode;

    /** 来源数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(message = "来源数量不能为空")
    @Pattern(regexp = "(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?", message = "来源数量须为非负数，整数部分最多 12 位，小数部分最多 6 位")
    private String quantity;

    /** 来源单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "来源单位不能为空")
    @Size(max = 20, message = "来源单位最多 20 个字符")
    @Pattern(regexp = TEXT, message = "来源单位不能含换行或控制字符")
    private String unit;

    /** 关联来源行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 60, message = "关联来源行号最多 60 个字符")
    @Pattern(regexp = TEXT, message = "关联来源行号不能含换行或控制字符")
    private String referenceLineNo;

    /**
     * 拒绝固定明细协议以外的属性。
     * @param name 未声明的属性名
     * @param value 未声明的内容，不记录原文
     */
    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        // 即使全局兼容未知属性，也不能把扩展载荷混入外部明细。
        throw new IllegalArgumentException("来源明细存在未登记的字段");
    }
}
