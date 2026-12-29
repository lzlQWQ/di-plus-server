package com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 主档、报表及导出共享同一筛选集。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicPallet", value = {"code", "name", "boxCount", "quantity", "remark", "createTime", "updateTime"})
public class PalletQueryDTO extends ExtensionQuery {
    /** 保留前导零。 */
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class})
    private String code;
    /** 模糊检索名称。 */
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class})
    private String name;
    /** 直属仓库。 */
    @SerializeAsString @Positive
    private Long warehouseId;
    /** 限定库位。 */
    @SerializeAsString @Positive
    private Long locationId;
    /** true 表示非空盘。 */
    private Boolean loaded;

    /** 组合固定筛选 -> 追加授权表头和稳定排序，调用者再收敛数据范围。 */
    public LambdaQueryWrapper<PalletEntity> toWrapper() {
        // 表头值与查询区取交集，空盘只取零箱数记录。
        var wrapper = Wrappers.lambdaQuery(PalletEntity.class)
                .like(StringUtils.isNotBlank(code), PalletEntity::getCode, StringUtils.trim(code))
                .like(StringUtils.isNotBlank(name), PalletEntity::getName, StringUtils.trim(name))
                .eq(warehouseId != null, PalletEntity::getWarehouseId, warehouseId)
                .eq(locationId != null, PalletEntity::getLocationId, locationId)
                .gt(Boolean.TRUE.equals(loaded), PalletEntity::getBoxCount, 0)
                .eq(Boolean.FALSE.equals(loaded), PalletEntity::getBoxCount, 0);
        // 页面传入列名仅作为白名单键。
        var columns = Map.<String, SFunction<PalletEntity, ?>>of("code", PalletEntity::getCode,
                "name", PalletEntity::getName, "remark", PalletEntity::getRemark, "boxCount", PalletEntity::getBoxCount,
                "quantity", PalletEntity::getQuantity, "createTime", PalletEntity::getCreateTime,
                "updateTime", PalletEntity::getUpdateTime);
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(PalletEntity::getCreateTime, PalletEntity::getId);
    }

    /** 仓位选项通过归属仓库和操作范围联动。 */
    @Data
    public static class Options {
        /** 仅接受两种关联字段。 */
        @NotNull @Pattern(regexp = "warehouseId|locationId")
        private String field;
        /** 所属仓库。 */
        @Positive @SerializeAsString
        private Long warehouseId;
        /** 已选仓位。 */
        @Positive @SerializeAsString
        private Long selectedId;
        /** 可见编码或名称。 */
        @Size(max = 100)
        private String keyword;
        /** 查询包含历史停用档案。 */
        private Boolean filter;
    }
}
