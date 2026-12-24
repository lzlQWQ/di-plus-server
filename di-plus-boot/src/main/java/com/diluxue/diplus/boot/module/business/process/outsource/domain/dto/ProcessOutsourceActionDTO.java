package com.diluxue.diplus.boot.module.business.process.outsource.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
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
 * 外发工序批量删除定位请求参数。
 *
 * <p>每条待删外发工序均需显式携带主键与乐观锁版本号，事务锁内全量校验无加工厂引用且版本匹配后整体逻辑删除。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessOutsourceActionDTO {

    /** 待删除的外发工序定位列表（单批 1–200 条，主键不可重复）。 */
    @Schema(description = "目标定位列表")
    @Valid
    @NotEmpty(message = "请至少选择一条外发工序")
    @Size(max = ProcessEnums.MAX_BATCH_SIZE, message = "单次最多操作 200 条记录")
    private List<@NotNull(message = "定位项不能为空") Target> items;

    /**
     * 单条外发工序定位与乐观锁版本载体。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Target {

        /** 外发工序主键 ID。 */
        @Schema(description = "外发工序主键 ID")
        @SerializeAsString
        @NotNull(message = "外发工序主键 ID 不能为空")
        @Positive(message = "外发工序主键 ID 必须为正数")
        private Long id;

        /** 外发工序乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }
}
