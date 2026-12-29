package com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingEntity;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 客户包装方案分页条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "salesPackaging", value = {"code", "name", "qtyStart", "qtyEnd", "lowLimit", "upLimit",
        "capacity", "unit", "length", "width", "height", "basePrice", "remark", "createTime", "updateTime"})
public class PackagingQueryDTO extends ExtensionQuery {
    /** 按方案名定位。 */
    @Size(max = 100)
    private String keyword;
    /** 树选中某个方案时精确筛选。 */
    @Positive
    @SerializeAsString
    private Long schemeId;
    /** 区分通用客户节点。 */
    private Boolean general;
    /** 客户专用方案筛选。 */
    @Positive
    @SerializeAsString
    private Long customerId;
    /** 停用状态筛选。 */
    private Boolean disabledFlag;

    /** 应用授权后的筛选 -> 公共表头映射 -> 创建时间倒序。 */
    public LambdaQueryWrapper<PackagingEntity> toWrapper() {
        // 仅接受服务端列映射，客户与供应商不使用前端任意文本筛选。
        var columns = Map.<String, SFunction<PackagingEntity, ?>>ofEntries(
                Map.entry("code", PackagingEntity::getCode),
                Map.entry("name", PackagingEntity::getName),
                Map.entry("qtyStart", PackagingEntity::getQtyStart),
                Map.entry("qtyEnd", PackagingEntity::getQtyEnd),
                Map.entry("lowLimit", PackagingEntity::getLowLimit),
                Map.entry("upLimit", PackagingEntity::getUpLimit),
                Map.entry("capacity", PackagingEntity::getCapacity),
                Map.entry("unit", PackagingEntity::getUnit),
                Map.entry("length", PackagingEntity::getLength),
                Map.entry("width", PackagingEntity::getWidth),
                Map.entry("height", PackagingEntity::getHeight),
                Map.entry("basePrice", PackagingEntity::getBasePrice),
                Map.entry("remark", PackagingEntity::getRemark),
                Map.entry("createTime", PackagingEntity::getCreateTime),
                Map.entry("updateTime", PackagingEntity::getUpdateTime));
        // 条件同时用于分页和总数。
        var query = Wrappers.lambdaQuery(PackagingEntity.class)
                .like(keyword != null && !keyword.isBlank(), PackagingEntity::getName, keyword)
                .eq(schemeId != null, PackagingEntity::getId, schemeId)
                .isNull(Boolean.TRUE.equals(general), PackagingEntity::getCustomerId)
                .eq(customerId != null, PackagingEntity::getCustomerId, customerId)
                .eq(disabledFlag != null, PackagingEntity::getDisabledFlag, disabledFlag);
        // 降序在数据库执行。
        return PageUtil.applyHeaders(this, query, columns, Map.of())
                .orderByDesc(PackagingEntity::getCreateTime, PackagingEntity::getId);
    }

    /** 可选实装量，空值时按订单量计算箱数。 */
    @Getter
    @Setter
    public static class Trial {
        /** 实际装箱数量，允许试算零件情形。 */
        @PositiveOrZero @Digits(integer = 14, fraction = 4)
        private BigDecimal packedQty;
    }
}
