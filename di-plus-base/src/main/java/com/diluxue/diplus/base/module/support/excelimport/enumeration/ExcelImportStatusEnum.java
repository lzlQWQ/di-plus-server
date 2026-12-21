package com.diluxue.diplus.base.module.support.excelimport.enumeration;
/**
 * 导入字符串状态契约，直接序列化名称，不适用数字业务枚举接口。
 * @author Codex
 * @since 2026/09/17
 */
public enum ExcelImportStatusEnum {
    /** 存在错误，全部业务表保持未写入。 */
    VALIDATION_FAILED,
    /** 全部通过且整批事务保存成功。 */
    SUCCESS
}

