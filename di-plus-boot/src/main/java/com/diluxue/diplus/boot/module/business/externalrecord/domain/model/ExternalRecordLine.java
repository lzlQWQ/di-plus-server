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

    /** 唯一键不接受空白、控制字符或不可见格式字符。 */
    public static final String KEY = "[^\\p{Z}\\p{C}]+";

    /** 只接收单行文本，不接受控制字符或不可见格式字符。 */
    public static final String TEXT = "[^\\p{C}]*";

    /** 来源行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 60)
    @Pattern(regexp = KEY)
    private String lineNo;

    /** 项目编码或款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 100)
    @Pattern(regexp = TEXT)
    private String itemCode;

    /** 来源数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Pattern(regexp = "(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?")
    private String quantity;

    /** 来源单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 20)
    @Pattern(regexp = TEXT)
    private String unit;

    /** 关联来源行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 60)
    @Pattern(regexp = TEXT)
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
