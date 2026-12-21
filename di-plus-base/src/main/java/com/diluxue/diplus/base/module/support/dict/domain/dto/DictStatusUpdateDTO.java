package com.diluxue.diplus.base.module.support.dict.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 字典启停状态更新请求。
 *
 * @author lzl
 * @since 2026/08/30
 */
@Data
public class DictStatusUpdateDTO {

    /** 字典或字典数据标识。 */
    @SerializeAsString
    @Schema(description = "字典数据id")
    @NotNull(message = "标识不能为空")
    private Long id;
}
