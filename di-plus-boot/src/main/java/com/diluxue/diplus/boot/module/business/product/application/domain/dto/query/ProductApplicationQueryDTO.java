package com.diluxue.diplus.boot.module.business.product.application.domain.dto.query;

import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.application.domain.entity.ProductApplicationEntity;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 款号申请查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productApplication", value = {"number","name","estimateQty","designDescription",
        "withdrawnFlag","createTime","updateTime"})
public class ProductApplicationQueryDTO extends ExtensionQuery {
    /** 仅按已授权申请单号检索。 */
    @Size(max = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;

    /** 仅按已授权货品名称检索。 */
    @Size(max = 160)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 执行流程：绑定独立检索词 -> 校验表头白名单 -> 按建档时间倒序，交给服务附加范围。 */
    public LambdaQueryWrapper<ProductApplicationEntity> toWrapper() {
        // 只按明确传入的可选条件匹配，避免多字段 OR 泄露。
        var wrapper = Wrappers.lambdaQuery(ProductApplicationEntity.class)
                .like(StringUtils.isNotBlank(name), ProductApplicationEntity::getName, StringUtils.strip(name))
                .like(StringUtils.isNotBlank(number), ProductApplicationEntity::getNumber, StringUtils.strip(number));
        // 同秒创建的记录以主键保持稳定顺序。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<ProductApplicationEntity, ?>>ofEntries(
                Map.entry("number", ProductApplicationEntity::getNumber),
                Map.entry("name", ProductApplicationEntity::getName),
                Map.entry("estimateQty", ProductApplicationEntity::getEstimateQty),
                Map.entry("designDescription", ProductApplicationEntity::getDesignDescription),
                Map.entry("withdrawnFlag", ProductApplicationEntity::getWithdrawnFlag),
                Map.entry("createTime", ProductApplicationEntity::getCreateTime),
                Map.entry("updateTime", ProductApplicationEntity::getUpdateTime)))
                .orderByDesc(ProductApplicationEntity::getCreateTime,ProductApplicationEntity::getId);
    }
}
