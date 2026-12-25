package com.diluxue.diplus.boot.module.business.product.brand.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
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
@PageParam.Headers(resource = "productBrand", value = {"id:", "code", "name", "sortOrder", "nameEn", "nameTw", "nameVi", "nameJa", "tianxinCode", "grossMarginRate", "remark", "disabledFlag", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class ProductBrandQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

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
        LambdaQueryWrapper<ProductBrandEntity> wrapper = Wrappers.lambdaQuery(ProductBrandEntity.class)
                .eq(disabledFlag != null, ProductBrandEntity::getDisabledFlag, disabledFlag)
                .and(term != null, group -> group.like(ProductBrandEntity::getCode, term)
                        .or().like(ProductBrandEntity::getName, term)
                        .or().like(ProductBrandEntity::getNameEn, term)
                        .or().like(ProductBrandEntity::getNameTw, term)
                        .or().like(ProductBrandEntity::getNameVi, term)
                        .or().like(ProductBrandEntity::getNameJa, term)
                        .or().like(ProductBrandEntity::getTianxinCode, term));
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<ProductBrandEntity, ?>>ofEntries(
                Map.entry("id", ProductBrandEntity::getId),
                Map.entry("code", ProductBrandEntity::getCode),
                Map.entry("name", ProductBrandEntity::getName),
                Map.entry("sortOrder", ProductBrandEntity::getSortOrder),
                Map.entry("nameEn", ProductBrandEntity::getNameEn),
                Map.entry("nameTw", ProductBrandEntity::getNameTw),
                Map.entry("nameVi", ProductBrandEntity::getNameVi),
                Map.entry("nameJa", ProductBrandEntity::getNameJa),
                Map.entry("tianxinCode", ProductBrandEntity::getTianxinCode),
                Map.entry("grossMarginRate", ProductBrandEntity::getGrossMarginRate),
                Map.entry("remark", ProductBrandEntity::getRemark),
                Map.entry("disabledFlag", ProductBrandEntity::getDisabledFlag),
                Map.entry("createTime", ProductBrandEntity::getCreateTime),
                Map.entry("updateTime", ProductBrandEntity::getUpdateTime)))
                .orderByAsc(ProductBrandEntity::getSortOrder)
                .orderByDesc(ProductBrandEntity::getCreateTime, ProductBrandEntity::getId);
    }
}
