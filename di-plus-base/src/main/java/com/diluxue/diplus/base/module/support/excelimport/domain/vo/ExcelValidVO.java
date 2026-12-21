package com.diluxue.diplus.base.module.support.excelimport.domain.vo;

import lombok.Data;
import java.util.List;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;

/**
 * 单行最新校验结论。
 * @author Codex
 * @since 2026/09/17
 */
@Data
public class ExcelValidVO<T> {
    /** 原 Excel 行号。 */
    private Integer rowNumber;

    /** 是否通过本轮所有校验。 */
    private Boolean valid;

    /** 按模板字段排序且去重的错误原因。 */
    private List<String> validationFailureReasons;

    /** 本轮校验失败的字段名，按模板顺序去重；正确字段不可编辑。 */
    private List<String> invalidFields;

    /** 保留可编辑的业务原始输入。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private T data;
}
