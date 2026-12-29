package com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity.ProductPriceRatioEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 价格系数筛选与专用试算参数。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productPriceRatio", value = {"code", "link", "noticeType", "orderType", "dispatchType", "multiple", "minQty", "maxQty", "effectiveDate", "specialType", "state", "createTime", "updateTime"})
public class ProductPriceRatioQueryDTO extends ExtensionQuery {

    /** 授权文本列关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;

    /** 状态。 */
    @Min(0)
    @Max(2)
    private Integer state;

    /** 限定可用字段并应用固定表头映射，分页与导出共用此条件。 */
    public LambdaQueryWrapper<ProductPriceRatioEntity> toWrapper() {
        // 精确筛选不能绕过当前查看权。
        var fields = FieldAccess.current();
        var wrapper = Wrappers.lambdaQuery(ProductPriceRatioEntity.class);
        if (state != null) {
            if (!fields.canView("productPriceRatio", "state")) throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
            wrapper.eq(ProductPriceRatioEntity::getState, state);
        }
        // 字符串字段名仅映射服务端枚举的实体属性。
        var columns = Map.<String, SFunction<ProductPriceRatioEntity, ?>>ofEntries(
                Map.entry("code", ProductPriceRatioEntity::getCode),
                Map.entry("link", ProductPriceRatioEntity::getLink),
                Map.entry("noticeType", ProductPriceRatioEntity::getNoticeType),
                Map.entry("orderType", ProductPriceRatioEntity::getOrderType),
                Map.entry("dispatchType", ProductPriceRatioEntity::getDispatchType),
                Map.entry("multiple", ProductPriceRatioEntity::getMultiple),
                Map.entry("minQty", ProductPriceRatioEntity::getMinQty),
                Map.entry("maxQty", ProductPriceRatioEntity::getMaxQty),
                Map.entry("effectiveDate", ProductPriceRatioEntity::getEffectiveDate),
                Map.entry("specialType", ProductPriceRatioEntity::getSpecialType),
                Map.entry("state", ProductPriceRatioEntity::getState),
                Map.entry("createTime", ProductPriceRatioEntity::getCreateTime),
                Map.entry("updateTime", ProductPriceRatioEntity::getUpdateTime));
        // 无授权文本列时不扩大搜索范围。
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            var visible = List.of("code", "link", "noticeType", "orderType", "dispatchType").stream()
                    .filter(key -> fields.canView("productPriceRatio", key)).map(columns::get).toList();
            if (visible.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "无授权搜索字段");
            wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 同值按创建时间和主键稳定翻页。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(ProductPriceRatioEntity::getCreateTime, ProductPriceRatioEntity::getId);
    }

    /** 仅接受规格与试算条件，不接收原价或源档案数据。 */
    @Data
    public static class Lookup {
        /** 来源规格主键。 */
        @NotNull
        @Positive
        @SerializeAsString
        private Long skuId;

        /** 试算时看到的规格版本。 */
        @NotNull
        @PositiveOrZero
        private Integer skuVersion;

        /** 适用仓库。 */
        @NotNull
        @Positive
        @SerializeAsString
        private Long warehouseId;

        /** 派工类型。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotBlank
        @Size(max = 50)
        private String dispatchType;

        /** 本次派工数量。 */
        @NotNull
        @Positive
        @Digits(integer = 10, fraction = 6)
        private BigDecimal quantity;
    }

    /** 按派工单读取现有计价。 */
    public record Dispatch(@NotNull @Positive Long dispatchId) {}

    /** 与派工单绑定的原价试算请求。 */
    public record Charge(@NotNull @Positive Long dispatchId,
                         @NotNull @jakarta.validation.Valid Lookup lookup) {}

    /** 计价标识防止撤销重建后的新记录。 */
    public record Reversal(@NotNull @Positive Long dispatchId, @NotNull @Positive Long id) {}
}