package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeFrontComponentEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeGeneratorPageTypeEnum;

/**
 * 代码生成 增加、修改的字段 模型
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class CodeInsertAndUpdateField {

    @NotBlank(message = "3.增加、修改 列名 不能为空")
    @Schema(description = "列名")
    private String columnName;

    @NotNull(message = "3.增加、修改  必须 不能为空")
    @Schema(description = "必须")
    private Boolean requiredFlag;

    @NotNull(message = "3.增加、修改  插入标识 不能为空")
    @Schema(description = "插入标识")
    private Boolean insertFlag;

    @NotNull(message = "3.增加、修改  更新标识 不能为空")
    @Schema(description = "更新标识")
    private Boolean updateFlag;

    /** 表单使用的组件类型，与管理端组件注册名称一致。
     * @see CodeFrontComponentEnum
     */
    @SchemaEnum(value = CodeFrontComponentEnum.class)
    @CheckEnum(value = CodeFrontComponentEnum.class, message = "3.增加、修改 组件类型 枚举值错误", required = true)
    private String frontComponent;

}
