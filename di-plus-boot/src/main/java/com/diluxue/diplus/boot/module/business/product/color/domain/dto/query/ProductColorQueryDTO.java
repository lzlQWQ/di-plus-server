package com.diluxue.diplus.boot.module.business.product.color.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.color.domain.entity.ProductColorEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 颜色档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productColor", value = {"id:", "categoryId", "code", "name", "nameEn", "nameTw", "nameVi", "nameJa", "customerColorCode", "customerColorName", "imageFileId", "commonFlag", "sortOrder", "approvedFlag", "approvedByName:approvedBy", "approvedTime", "disabledFlag", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class ProductColorQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 颜色分类 ID。 */
    @Schema(description = "颜色分类 ID")
    @SerializeAsString
    private Long categoryId;

    /** 款号带入时排除限定物料使用的颜色，不返回分类用途字段。 */
    @Schema(description = "只取成衣可用色")
    private Boolean garmentOnly;

    /** 常用色标记。 */
    @Schema(description = "常用色标记")
    private Boolean commonFlag;

    /** 颜色审核状态。 */
    @Schema(description = "颜色审核状态")
    private Boolean approvedFlag;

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
    public LambdaQueryWrapper<ProductColorEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // OR 查询集中在括号内，避免绕过后续的范围条件。
        LambdaQueryWrapper<ProductColorEntity> wrapper = Wrappers.lambdaQuery(ProductColorEntity.class)
                .eq(categoryId != null, ProductColorEntity::getCategoryId, categoryId)
                .apply(Boolean.TRUE.equals(garmentOnly), "NOT EXISTS (SELECT 1 FROM product_color_category c"
                        + " WHERE c.id = product_color.category_id AND c.deleted = 0 AND c.category_type = 2)")
                .eq(commonFlag != null, ProductColorEntity::getCommonFlag, commonFlag)
                .eq(approvedFlag != null, ProductColorEntity::getApprovedFlag, approvedFlag)
                .eq(disabledFlag != null, ProductColorEntity::getDisabledFlag, disabledFlag)
                .and(term != null, group -> group.like(ProductColorEntity::getCode, term)
                        .or().like(ProductColorEntity::getName, term)
                        .or().like(ProductColorEntity::getNameEn, term)
                        .or().like(ProductColorEntity::getNameTw, term)
                        .or().like(ProductColorEntity::getNameVi, term)
                        .or().like(ProductColorEntity::getNameJa, term)
                        .or().like(ProductColorEntity::getCustomerColorCode, term)
                        .or().like(ProductColorEntity::getCustomerColorName, term));
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(applyImageFilter(wrapper), wrapper, Map.<String, SFunction<ProductColorEntity, ?>>ofEntries(
                Map.entry("id", ProductColorEntity::getId),
                Map.entry("categoryId", ProductColorEntity::getCategoryId),
                Map.entry("code", ProductColorEntity::getCode),
                Map.entry("name", ProductColorEntity::getName),
                Map.entry("nameEn", ProductColorEntity::getNameEn),
                Map.entry("nameTw", ProductColorEntity::getNameTw),
                Map.entry("nameVi", ProductColorEntity::getNameVi),
                Map.entry("nameJa", ProductColorEntity::getNameJa),
                Map.entry("customerColorCode", ProductColorEntity::getCustomerColorCode),
                Map.entry("customerColorName", ProductColorEntity::getCustomerColorName),
                Map.entry("imageFileId", ProductColorEntity::getImageFileId),
                Map.entry("commonFlag", ProductColorEntity::getCommonFlag),
                Map.entry("sortOrder", ProductColorEntity::getSortOrder),
                Map.entry("approvedFlag", ProductColorEntity::getApprovedFlag),
                Map.entry("approvedTime", ProductColorEntity::getApprovedTime),
                Map.entry("disabledFlag", ProductColorEntity::getDisabledFlag),
                Map.entry("createTime", ProductColorEntity::getCreateTime),
                Map.entry("updateTime", ProductColorEntity::getUpdateTime)))
                .orderByAsc(ProductColorEntity::getSortOrder)
                .orderByDesc(ProductColorEntity::getCreateTime, ProductColorEntity::getId);
    }

    /**
     * 色图列按是否已关联图片匹配。先验证原始查询的字段权限，再让通用查询处理其余表头。
     * @param wrapper 本次查询的条件
     * @return 不含色图筛选的表头条件，保留原排序，不修改请求对象
     */
    private ProductColorQueryDTO applyImageFilter(LambdaQueryWrapper<ProductColorEntity> wrapper) {
        if (getHeaderFilters() == null || getHeaderFilters().isEmpty()) {
            return this;
        }
        PageUtil.validateHeaders(this);
        ProductColorQueryDTO headers = new ProductColorQueryDTO();
        headers.setHeaderSort(getHeaderSort());
        headers.setHeaderFilters(getHeaderFilters().stream()
                .filter(filter -> !"imageFileId".equals(filter.getField())).toList());
        for (HeaderFilter filter : getHeaderFilters()) {
            if ("imageFileId".equals(filter.getField())) {
                // 与其他表头保持包含匹配。两个标签均不命中时，条件互斥，结果为空。
                String term = filter.getTerm();
                wrapper.isNull(!"有图".contains(term), ProductColorEntity::getImageFileId)
                        .isNotNull(!"无图".contains(term), ProductColorEntity::getImageFileId);
            }
        }
        return headers;
    }
}
