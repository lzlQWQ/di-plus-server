package com.diluxue.diplus.boot.module.business.material.control.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 物料超数控制单条或批量带乐观锁版本的定位动作入参（复用承载独立删除、审核与撤消审核）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class MaterialOverageControlActionDTO {

    /** 待操作的目标规则定位与乐观锁版本列表（1–200 条）。 */
    @Schema(description = "目标规则定位与版本列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "请至少选择一条物料超数控制规则")
    @Size(max = MaterialOverageControlEnums.MAX_BATCH_SIZE, message = "单次最多操作 200 条规则")
    @Valid
    private List<Item> items;

    /**
     * 单条规则乐观锁定位项。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Item {

        /** 规则主键 ID。 */
        @Schema(description = "规则主键 ID", requiredMode = Schema.RequiredMode.REQUIRED)
        @SerializeAsString
        @NotNull(message = "规则主键 ID 不能为空")
        @Positive(message = "规则主键 ID 必须为正数")
        private Long id;

        /** 期望乐观锁版本号。 */
        @Schema(description = "乐观锁版本号", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "规则版本号不能为空")
        @PositiveOrZero(message = "规则版本号不能小于 0")
        private Integer version;
    }
}
