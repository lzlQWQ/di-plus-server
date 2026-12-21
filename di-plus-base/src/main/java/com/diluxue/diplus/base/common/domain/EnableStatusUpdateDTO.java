package com.diluxue.diplus.base.common.domain;

import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 列表启停请求，只接收目标记录和期望状态。
 *
 * @author lzl
 * @since 2026/12/14
 */
@Data
public class EnableStatusUpdateDTO {

    /** 要修改启用状态的记录主键。 */
    @SerializeAsString
    @NotNull(message = "记录标识不能为空")
    private Long id;

    /** 目标启用状态，取值见 {@link EnableStatusEnum}。 */
    @Schema(description = "目标状态：1 启用，0 禁用")
    @NotNull(message = "启用状态不能为空")
    @CheckEnum(value = EnableStatusEnum.class, message = "启用状态值不合法")
    private Integer status;
}
