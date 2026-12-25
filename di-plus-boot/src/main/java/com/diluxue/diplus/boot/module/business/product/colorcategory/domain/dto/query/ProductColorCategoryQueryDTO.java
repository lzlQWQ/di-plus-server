package com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.entity.ProductColorCategoryEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 颜色分类查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productColorCategory", value = {"id:", "code", "name", "categoryType", "nameEn", "nameTw", "nameVi", "nameJa", "threadFlag", "sortOrder", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class ProductColorCategoryQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 父分类 ID，根节点为空。 */
    @Schema(description = "父分类 ID，根节点为空")
    @SerializeAsString
    private Long parentId;

    /** 线色分类标记。 */
    @Schema(description = "线色分类标记")
    private Boolean threadFlag;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<ProductColorCategoryEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // OR 查询集中在括号内，避免绕过后续的范围条件。
        LambdaQueryWrapper<ProductColorCategoryEntity> wrapper = Wrappers.lambdaQuery(ProductColorCategoryEntity.class)
                .eq(parentId != null, ProductColorCategoryEntity::getParentId, parentId)
                .eq(threadFlag != null, ProductColorCategoryEntity::getThreadFlag, threadFlag)
                .and(term != null, group -> group.like(ProductColorCategoryEntity::getCode, term)
                        .or().like(ProductColorCategoryEntity::getName, term)
                        .or().like(ProductColorCategoryEntity::getNameEn, term)
                        .or().like(ProductColorCategoryEntity::getNameTw, term)
                        .or().like(ProductColorCategoryEntity::getNameVi, term)
                        .or().like(ProductColorCategoryEntity::getNameJa, term));
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<ProductColorCategoryEntity, ?>>ofEntries(
                Map.entry("id", ProductColorCategoryEntity::getId),
                Map.entry("code", ProductColorCategoryEntity::getCode),
                Map.entry("name", ProductColorCategoryEntity::getName),
                Map.entry("categoryType", ProductColorCategoryEntity::getCategoryType),
                Map.entry("nameEn", ProductColorCategoryEntity::getNameEn),
                Map.entry("nameTw", ProductColorCategoryEntity::getNameTw),
                Map.entry("nameVi", ProductColorCategoryEntity::getNameVi),
                Map.entry("nameJa", ProductColorCategoryEntity::getNameJa),
                Map.entry("threadFlag", ProductColorCategoryEntity::getThreadFlag),
                Map.entry("sortOrder", ProductColorCategoryEntity::getSortOrder),
                Map.entry("createTime", ProductColorCategoryEntity::getCreateTime),
                Map.entry("updateTime", ProductColorCategoryEntity::getUpdateTime)))
                .orderByAsc(ProductColorCategoryEntity::getSortOrder)
                .orderByDesc(ProductColorCategoryEntity::getCreateTime, ProductColorCategoryEntity::getId);
    }
}
