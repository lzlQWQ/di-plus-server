package com.diluxue.diplus.base.module.support.dict.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.dict.constant.DictDataStyleEnum;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 字典数据表 更新表单
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class DictDataUpdateDTO {

    @Schema(description = "字典id", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "字典id 不能为空")
    @SerializeAsString
    private Long dictId;

    @Schema(description = "字典项值", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "字典项值 不能为空")
    private String dataValue;

    @Schema(description = "字典项显示名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "字典项显示名称 不能为空")
    private String dataLabel;

    @SchemaEnum(value = DictDataStyleEnum.class, desc = "数据样式")
    @CheckEnum(message = "样式参数错误", value = DictDataStyleEnum.class)
    private String dataStyle;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "排序（越大越靠前）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "排序（越大越靠前） 不能为空")
    private Integer sortOrder;

    @Schema(description = "字典数据id", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "字典数据id 不能为空")
    @SerializeAsString
    private Long id;

    @Schema(description = "字典数据编码", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "字典数据编码 不能为空")
    private String dictCode;


}
