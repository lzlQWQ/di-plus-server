package com.diluxue.diplus.base.module.support.excelimport.domain.vo;

import lombok.Data;
import java.util.List;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;

/**
 * 整批导入结果。
 * @author Codex
 * @since 2026/09/17
 */
@Data
public class ExcelImportResultVO<T> {
    /** 整批状态，参见 {@link ExcelImportStatusEnum}。 */
    private ExcelImportStatusEnum status;

    /** 本轮有效数据行总数。 */
    private Integer totalCount;

    /** 本轮通过校验的行数。 */
    private Integer validCount;

    /** 本轮未通过校验的行数。 */
    private Integer invalidCount;

    /** 事务成功保存行数，校验失败时为零。 */
    private Integer savedCount;

    /** 包括正确行及错误行的全量结果。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ExcelValidVO<T>> rows;
}

