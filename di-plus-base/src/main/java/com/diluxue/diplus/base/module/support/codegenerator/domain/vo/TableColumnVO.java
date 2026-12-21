
package com.diluxue.diplus.base.module.support.codegenerator.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 列
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class TableColumnVO {

    @Schema(description = "列名")
    private String columnName;

    @Schema(description = "列描述")
    private String columnComment;

    @Schema(description = "数据类型varchar")
    private String dataType;

    /** 对应 information_schema.columns.CHARACTER_MAXIMUM_LENGTH；仅 char/varchar/text 等字符串列有值，用于代码生成长度校验；longtext 长度约 42 亿超出 Integer 范围，故使用 Long。 */
    @Schema(description = "字符最大长度")
    private Long characterMaximumLength;

    @Schema(description = "是否为空")
    private Boolean nullableFlag;

    @Schema(description = "是否为主键")
    private Boolean primaryKeyFlag;

    @Schema(description = "是否递增")
    private Boolean autoIncreaseFlag;

    // --------------- 临时字段 -------------------

    @Schema(hidden = true)
    private String columnKey;

    @Schema(hidden = true)
    private String extra;

    @Schema(hidden = true)
    private String isNullable;
}
