package com.diluxue.diplus.boot.module.business.product.brand.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 品牌档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductBrandQueryDTO extends PageParam {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<ProductBrandEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // OR 查询集中在括号内，避免绕过后续的范围条件。
        return Wrappers.lambdaQuery(ProductBrandEntity.class)
                .eq(disabledFlag != null, ProductBrandEntity::getDisabledFlag, disabledFlag)
                .and(term != null, group -> group.like(ProductBrandEntity::getCode, term)
                        .or().like(ProductBrandEntity::getName, term)
                        .or().like(ProductBrandEntity::getNameEn, term)
                        .or().like(ProductBrandEntity::getNameTw, term)
                        .or().like(ProductBrandEntity::getNameVi, term)
                        .or().like(ProductBrandEntity::getNameJa, term)
                        .or().like(ProductBrandEntity::getTianxinCode, term))
                .orderByDesc(ProductBrandEntity::getCreateTime, ProductBrandEntity::getId);
    }
}
