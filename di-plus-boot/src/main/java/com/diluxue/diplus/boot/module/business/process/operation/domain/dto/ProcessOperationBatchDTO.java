package com.diluxue.diplus.boot.module.business.process.operation.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 工序档案专用批量动作请求参数，供启停、审核/撤审、删除、移动分类与前置工序生成端点复用。
 *
 * <p>各端点在服务层按白名单严格核验对应必填项并拒绝无关或越界参数。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessOperationBatchDTO {

    /** 目标工序定位与乐观锁版本号列表（1–200 条；前置工序生成端点可留空以处理当前分类全部工序）。 */
    @Schema(description = "目标工序定位列表")
    @Size(max = ProcessEnums.MAX_BATCH_SIZE, message = "单次最多操作 200 条工序")
    @Valid
    private List<@NotNull(message = "目标工序定位不能为空") Item> items;

    /** 目标工序分类 ID（仅 {@code PUT /move-category} 移动分类端点使用）。 */
    @Schema(description = "目标工序分类 ID（仅移动分类使用）")
    @SerializeAsString
    @Positive(message = "目标工序分类 ID 必须为正数")
    private Long targetCategoryId;

    /** 当前选中工序分类 ID（仅 {@code POST /generate-pre} 前置工序生成端点使用）。 */
    @Schema(description = "所属工序分类 ID（仅前置工序生成使用）")
    @SerializeAsString
    @Positive(message = "所属工序分类 ID 必须为正数")
    private Long categoryId;

    /**
     * 单条工序乐观锁定位项。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Item {

        /** 工序主键 ID。 */
        @Schema(description = "工序主键 ID")
        @SerializeAsString
        @NotNull(message = "工序 ID 不能为空")
        @Positive(message = "工序 ID 必须为正数")
        private Long id;

        /** 工序乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }
}
