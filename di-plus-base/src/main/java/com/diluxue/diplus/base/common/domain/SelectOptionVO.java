package com.diluxue.diplus.base.common.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 通用下拉选择项。
 *
 * <p>用于在各业务模块间统一传输轻量的标识与展示文本，避免将完整领域对象暴露给仅需选择项的接口。</p>
 *
 * @author Codex
 * @since 2026/09/03
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SelectOptionVO {

    /**
     * 选项业务标识，JSON 响应中必须保持字符串以避免 Long 精度丢失。
     */
    @Schema(description = "选项业务标识")
    @SerializeAsString
    private Long value;

    /**
     * 供客户端直接展示的选项文本。
     */
    @Schema(description = "选项展示文本")
    private String label;
}
