package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeGeneratorPageTypeEnum;

import java.util.List;

/**
 * 代码生成 增加、修改 模型
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class CodeInsertAndUpdate {

    @NotNull(message = "3.增加、修改 是否支持增加、修改 不能为空")
    private Boolean isSupportInsertAndUpdate;

    /** 新增和修改表单的展示容器；历史配置未记录时默认使用抽屉，显式值保持原样。 */
    @SchemaEnum(CodeGeneratorPageTypeEnum.class)
    @CheckEnum(value = CodeGeneratorPageTypeEnum.class, message = "3.增加、修改 增加、修改 页面类型 枚举值错误")
    private String pageType = CodeGeneratorPageTypeEnum.DRAWER.getValue().toString();

    /**
     * 新增和修改表单的展示宽度百分比，前端输入 1～100 的整数，模板输出时追加百分号。
     */
    @NotNull(message = "3.增加、修改 表单宽度百分比 不能为空")
    @Min(value = 1, message = "3.增加、修改 表单宽度百分比 必须大于0")
    @Max(value = 100, message = "3.增加、修改 表单宽度百分比 不能大于100")
    @Schema(description = "新增和修改表单宽度百分比，取值为1～100的整数", example = "85")
    private Integer width;

    @NotNull(message = "3.增加、修改 每行字段数量 不能为空")
    @Schema(description = "每行字段数量")
    private Integer countPerLine;

    @Schema(description = "字段列表")
    private List<CodeInsertAndUpdateField> fieldList;

}
