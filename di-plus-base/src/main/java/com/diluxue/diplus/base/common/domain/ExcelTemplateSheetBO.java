package com.diluxue.diplus.base.common.domain;

import lombok.Data;
import java.util.List;

/**
 * 单张固定模板工作表的填充内容。
 * @author wwm
 * @since 2026/10/09
 */
@Data
public class ExcelTemplateSheetBO {
    /** 最终工作表名称。 */
    private String name;
    /** 服务端组装的单元格最终内容。 */
    private List<ExcelTemplateCellBO> cells;
}
