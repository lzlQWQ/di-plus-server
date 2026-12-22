package com.diluxue.diplus.boot.module.business.product.category.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 款号分类查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductCategoryQueryDTO extends PageParam {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 父分类 ID，根节点为空。 */
    @Schema(description = "父分类 ID，根节点为空")
    @SerializeAsString
    private Long parentId;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<ProductCategoryEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // OR 查询集中在括号内，避免绕过后续的范围条件。
        return Wrappers.lambdaQuery(ProductCategoryEntity.class)
                .eq(parentId != null, ProductCategoryEntity::getParentId, parentId)
                .and(term != null, group -> group.like(ProductCategoryEntity::getCode, term)
                        .or().like(ProductCategoryEntity::getName, term)
                        .or().like(ProductCategoryEntity::getNameEn, term)
                        .or().like(ProductCategoryEntity::getNameTw, term)
                        .or().like(ProductCategoryEntity::getNameVi, term)
                        .or().like(ProductCategoryEntity::getNameJa, term))
                .orderByAsc(ProductCategoryEntity::getSortOrder)
                .orderByDesc(ProductCategoryEntity::getCreateTime, ProductCategoryEntity::getId);
    }
}
