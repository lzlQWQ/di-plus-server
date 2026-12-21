package com.diluxue.diplus.base.module.support.message.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 消息已读状态更新请求。
 *
 * @author lzl
 * @since 2026/08/30
 */
@Data
public class BusinessMessageReadDTO {

    /** 消息标识，用于指定待标记已读的消息。 */
    @SerializeAsString
    @Schema(description = "消息id")
    @NotNull(message = "消息id不能为空")
    private Long id;
}
