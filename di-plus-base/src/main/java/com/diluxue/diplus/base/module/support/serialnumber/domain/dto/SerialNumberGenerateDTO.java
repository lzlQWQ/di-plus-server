package com.diluxue.diplus.base.module.support.serialnumber.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 单据序列号 生成表单
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class SerialNumberGenerateDTO {

    @Schema(description = "单号id")
    @NotNull(message = "单号id不能为空")
    @SerializeAsString
    private Integer id;

    @Schema(description = "生成的数量")
    @NotNull(message = "生成的数量")
    private Integer count;

}
