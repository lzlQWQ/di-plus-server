package com.diluxue.diplus.boot.module.business.product.category.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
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
@PageParam.Headers(resource = "productCategory", value = {"id:", "code", "name", "nameEnAbbr", "industryCode", "standard", "customized", "nameEn", "nameTw", "nameVi", "nameJa", "sortOrder", "remark", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class ProductCategoryQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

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
        LambdaQueryWrapper<ProductCategoryEntity> wrapper = Wrappers.lambdaQuery(ProductCategoryEntity.class)
                .eq(parentId != null, ProductCategoryEntity::getParentId, parentId)
                .and(term != null, group -> group.like(ProductCategoryEntity::getCode, term)
                        .or().like(ProductCategoryEntity::getName, term)
                        .or().like(ProductCategoryEntity::getNameEn, term)
                        .or().like(ProductCategoryEntity::getNameTw, term)
                        .or().like(ProductCategoryEntity::getNameVi, term)
                        .or().like(ProductCategoryEntity::getNameJa, term));
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<ProductCategoryEntity, ?>>ofEntries(
                Map.entry("id", ProductCategoryEntity::getId),
                Map.entry("code", ProductCategoryEntity::getCode),
                Map.entry("name", ProductCategoryEntity::getName),
                Map.entry("nameEnAbbr", ProductCategoryEntity::getNameEnAbbr),
                Map.entry("industryCode", ProductCategoryEntity::getIndustryCode),
                Map.entry("standard", ProductCategoryEntity::getStandard),
                Map.entry("customized", ProductCategoryEntity::getCustomized),
                Map.entry("nameEn", ProductCategoryEntity::getNameEn),
                Map.entry("nameTw", ProductCategoryEntity::getNameTw),
                Map.entry("nameVi", ProductCategoryEntity::getNameVi),
                Map.entry("nameJa", ProductCategoryEntity::getNameJa),
                Map.entry("sortOrder", ProductCategoryEntity::getSortOrder),
                Map.entry("remark", ProductCategoryEntity::getRemark),
                Map.entry("createTime", ProductCategoryEntity::getCreateTime),
                Map.entry("updateTime", ProductCategoryEntity::getUpdateTime)))
                .orderByAsc(ProductCategoryEntity::getSortOrder)
                .orderByDesc(ProductCategoryEntity::getCreateTime, ProductCategoryEntity::getId);
    }
}
