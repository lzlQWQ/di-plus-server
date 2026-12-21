package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeFrontLanguageEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 代码生成 基础数据 模型
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class CodeBasic {

    /** 代码生成前端模板的目标语言；历史 JSON 缺失该属性时默认输出 TypeScript。 */
    @SchemaEnum(value = CodeFrontLanguageEnum.class, desc = "前端语言")
    @CheckEnum(value = CodeFrontLanguageEnum.class, required = true, message = "1.基础命名 前端语言 枚举值错误")
    private String frontLanguage = CodeFrontLanguageEnum.TS.getValue();

    /** 基础包下的业务模块名，用于组成生成 Java 类型的完整包路径。 */
    @Schema(description = "模块名")
    @NotBlank(message = "1.基础命名 模块名 不能为空")
    private String moduleName;

    /** 生成页面菜单的上级菜单编码，用于在生成 SQL 中定位目录或菜单类型的父节点；留空时生成顶级菜单。 */
    @Schema(description = "上级菜单编码，可选，留空生成顶级菜单", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Size(max = 50, message = "1.基础命名 上级菜单编码 长度不能超过50个字符")
    private String parentMenuNo;

    /** 生成 Java 类型的类名，独立于包路径中的模块名。 */
    @Schema(description = "Java类名")
    private String javaClassName;

    /** 生成 Java 包路径的基础前缀，模块名会追加在该前缀之后。 */
    @Schema(description = "java包名")
    @NotBlank(message = "1.基础命名 java包名 不能为空")
    private String javaPackageName;

    /** 生成类和前端文件使用的业务说明。 */
    @Schema(description = "注释")
    @NotBlank(message = "1.基础命名 注释 不能为空")
    private String description;

    /** 前端模板注释中的作者名称。 */
    @Schema(description = "前端作者")
    @NotBlank(message = "1.基础命名 前端作者 不能为空")
    private String frontAuthor;

    /** 前端模板注释中的创建时间。 */
    @Schema(description = "前端时间")
    @NotNull(message = "1.基础命名 前端时间 不能为空")
    private LocalDateTime frontDate;

    /** 后端模板注释中的作者名称。 */
    @Schema(description = "后端作者")
    @NotBlank(message = "1.基础命名 后端作者 不能为空")
    private String backendAuthor;

    /** 后端模板注释中的创建时间。 */
    @Schema(description = "后端时间")
    @NotNull(message = "1.基础命名 后端时间 不能为空")
    private LocalDateTime backendDate;

}
