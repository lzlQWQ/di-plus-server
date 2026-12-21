package com.diluxue.diplus.base.common.domain;

import lombok.Data;


/**
 * 固定模板中需要填充的文本单元格。
 * @author wwm
 * @since 2026/10/09
 */
@Data
public class ExcelTemplateCellBO {
    /** 从零开始的模板行坐标。 */
    private int row;
    /** 从零开始的模板列坐标。 */
    private int column;
    /** 按纯文本写入的最终展示值，不解析公式。 */
    private String text;
    /** 无效日期单元格使用灰底不可填写标记。 */
    private boolean disabled;
}
