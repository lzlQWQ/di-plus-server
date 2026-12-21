package com.diluxue.diplus.base.module.support.excelimport.domain.dto;

import lombok.Data;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelRowNumberDeserializer;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;

/**
 * 原 Excel 行号及业务原始输入。
 * @author Codex
 * @since 2026/09/17
 */
@Data
public class ExcelImportRowDTO<T> {
    /** 原 Excel 行号，从一开始。 */
    @JsonDeserialize(using = ExcelRowNumberDeserializer.class)
    private Integer rowNumber;

    /** 业务原始字段，不承载实体或校验结论。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private T data;
}
