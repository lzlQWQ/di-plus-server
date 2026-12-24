package com.diluxue.diplus.boot.module.business.process.category.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 工序分类跨级子树移动请求参数（{@code PUT /admin/process/category/move}）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessCategoryMoveDTO {

    /** 待移动工序分类主键 ID。 */
    @Schema(description = "分类主键 ID")
    @SerializeAsString
    @NotNull(message = "工序分类 ID 不能为空")
    @Positive(message = "工序分类 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 目标上级分类 ID（0 或留空表示移至顶级）。 */
    @Schema(description = "目标上级分类 ID（0 或留空表示移至顶级）")
    @SerializeAsString
    @JsonAlias("parentId")
    @PositiveOrZero(message = "目标上级分类 ID 不能为负数")
    private Long targetParentId;
}
