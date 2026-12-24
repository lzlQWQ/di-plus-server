package com.diluxue.diplus.boot.module.business.process.outsource.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 外发工序列表行内快捷开关更新请求参数。
 *
 * <p>仅允许修改 {@link ProcessEnums.OutsourceSwitchField} 白名单内的 4 个字段
 * （{@code status}、{@code isWholeSew}、{@code isScanInFilter}、{@code isOutsourceCut}），
 * 服务端严格校验目标字段修改权限、乐观锁版本号及加工类型边界。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessOutsourceSwitchDTO {

    /** 外发工序主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @NotNull(message = "外发工序主键 ID 不能为空")
    @Positive(message = "外发工序主键 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /**
     * 目标开关字段名（仅允许白名单 4 项）。
     *
     * @see ProcessEnums.OutsourceSwitchField
     */
    @Schema(description = "目标开关字段：status / isWholeSew / isScanInFilter / isOutsourceCut")
    @NotBlank(message = "目标开关字段不能为空")
    private String field;

    /**
     * 目标开关取值（0 否/停用，1 是/启用）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "目标取值：0或1")
    @NotNull(message = "目标开关取值不能为空")
    @Min(value = 0, message = "开关取值仅支持 0 或 1")
    @Max(value = 1, message = "开关取值仅支持 0 或 1")
    private Integer value;
}
