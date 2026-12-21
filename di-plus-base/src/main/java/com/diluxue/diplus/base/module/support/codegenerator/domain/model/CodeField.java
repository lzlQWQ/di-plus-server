package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 代码生成 基础字段 模型
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class CodeField {

    @Schema(description = "列")
    @NotBlank(message = " 2.字段列表 列名 不能为空")
    private String columnName;

    @Schema(description = "列备注")
    private String columnComment;

    @Schema(description = "字段名词")
    @NotBlank(message = "2.字段列表 字段名词 不能为空")
    private String label;

    @Schema(description = "字段命名")
    @NotBlank(message = "2.字段列表 字段命名 不能为空")
    private String fieldName;

    @Schema(description = "java类型")
    private String javaType;

    @Schema(description = "js类型")
    private String jsType;

    /** 数据库实时列类型，保存及查询回显时由服务端元数据覆盖。 */
    @Schema(description = "数据库列类型")
    private String dataType;

    /** 数据库实时字符最大长度，保存及查询回显时由服务端元数据覆盖；仅字符串列有值。 */
    @Schema(description = "字符最大长度")
    private Long maxLength;

    /** JSON 列专属配置；分支完整性由保存服务结合 columnName 校验，确保错误可定位到具体列。 */
    @Schema(description = "JSON字段配置")
    private CodeJsonConfig jsonConfig;

    @Schema(description = "字典key")
    private String dict;

    @Schema(description = "枚举名称")
    private String enumName;

    @Schema(description = "主键")
    @NotNull(message = "2.字段列表 主键 不能为空")
    private Boolean primaryKeyFlag;

    @Schema(description = "自增")
    @NotNull(message = "2.字段列表 自增 不能为空")
    private Boolean autoIncreaseFlag;

}
