package com.diluxue.diplus.boot.module.business.externalrecord.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 按详情中的原始位置更正已有明细。仅在本地版本匹配时使用，业务列按实际提交逐项授权。
 * 省略的列沿用原值。合并后复用完整明细的校验规则。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
public class ExternalRecordLinePatchDTO {

    /** 原始详情明细数组下标，从零开始。 */
    @JsonDeserialize(using = ExternalRecordIntegerDeserializer.class)
    @NotNull(message = "请指定原明细位置")
    @PositiveOrZero(message = "原明细位置不能为负数")
    @Max(value = 99, message = "原明细位置不能超过 99")
    private Integer index;

    /** 来源行号。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String lineNo;

    /** 项目编码或款号。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemCode;

    /** 数量，沿用十进制字符串。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String quantity;

    /** 单位。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String unit;

    /** 关联来源行号，显式空串清空。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String referenceLineNo;

    /**
     * 拒绝行定位与业务更正以外的属性。
     * @param name 未登记属性名
     * @param value 不记录原始值
     */
    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        // 不将调用方透传内容合入明细。
        throw new IllegalArgumentException("明细更正存在未登记的字段");
    }
}
