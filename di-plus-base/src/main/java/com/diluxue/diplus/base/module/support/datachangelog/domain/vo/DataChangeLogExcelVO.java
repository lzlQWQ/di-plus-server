package com.diluxue.diplus.base.module.support.datachangelog.domain.vo;

import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 日志导出只取清单列。人员主键、结构化明细和原始快照不得写入工作簿。
 * @author Codex
 * @since 2026/12/23
 */
@Data
public class DataChangeLogExcelVO {

    /** 业务发生时间，旧记录回退创建时间。 */
    @ExcelProperty("操作时间")
    private String occurred;

    /** 业务类型中文名。 */
    @ExcelProperty("业务类型")
    private String business;

    /** 业务主键按文本保留全部位数。 */
    @ExcelProperty("目标数据编号")
    private String target;

    /** 已授权的操作名称。 */
    @ExcelProperty("操作")
    private String operation;

    /** 由审计切面生成的变更摘要。 */
    @ExcelProperty("变更摘要")
    private String summary;

    /** 操作人姓名快照。 */
    @ExcelProperty("操作人")
    private String operator;

    /** 供排障关联请求。 */
    @ExcelProperty("请求编号")
    private String requestId;
}
