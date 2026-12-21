package com.diluxue.diplus.base.module.support.excelimport.domain.dto;

import lombok.Data;

import java.util.List;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;

/**
 * 整批修正数据请求。
 *
 * @author Codex
 * @since 2026/09/17
 */
@Data
public class ExcelImportRequestDTO<T> {
    /**
     * 包括上一轮正确行在内的全量原始行。
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ExcelImportRowDTO<T>> rows;
}

