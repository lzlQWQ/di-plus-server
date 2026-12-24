package com.diluxue.diplus.boot.module.business.process.part.domain.dto.query;

import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 部位档案树查询与树序导出共用参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessPartQueryDTO {

    /**
     * 部位类型（必填：1 裁床部位、2 工序部位、3 来料部位、5 整件部位）。
     *
     * @see ProcessEnums.PartType
     */
    @Schema(description = "部位类型：1裁床部位、2工序部位、3来料部位、5整件部位")
    @NotNull(message = "部位类型不能为空")
    @CheckEnum(value = ProcessEnums.PartType.class, message = "部位类型取值不合法")
    private Integer partType;

    /** 综合模糊关键词（匹配编码、编码简称、名称）。 */
    @Schema(description = "关键词")
    @Size(max = 100, message = "关键词最多 100 字符")
    private String keyword;

    /** 部位编码模糊筛选。 */
    @Schema(description = "部位编码")
    @Size(max = 64, message = "部位编码最多 64 字符")
    private String code;

    /** 部位名称模糊筛选。 */
    @Schema(description = "部位名称")
    @Size(max = 100, message = "部位名称最多 100 字符")
    private String name;

    /**
     * 启停状态筛选（0 停用、1 启用）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "启停状态：0停用、1启用")
    @CheckEnum(value = ProcessEnums.EnableStatus.class, message = "启停状态取值不合法")
    private Integer status;

    /** 备注模糊筛选。 */
    @Schema(description = "备注")
    @Size(max = 255, message = "备注最多 255 字符")
    private String remark;
}
