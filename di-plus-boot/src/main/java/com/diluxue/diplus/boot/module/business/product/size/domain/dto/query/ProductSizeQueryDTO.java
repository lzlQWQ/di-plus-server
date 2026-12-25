package com.diluxue.diplus.boot.module.business.product.size.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 尺码档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productSize", value = {"id:", "groupId", "code", "name", "customerCode", "customerProductName", "aliasName", "sizeSpec", "cupModel", "model1", "model2", "model3", "model4", "sortOrder", "disabledFlag", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class ProductSizeQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 尺码组 ID。 */
    @Schema(description = "尺码组 ID")
    @SerializeAsString
    private Long groupId;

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
    public LambdaQueryWrapper<ProductSizeEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // OR 查询集中在括号内，避免绕过后续的范围条件。
        LambdaQueryWrapper<ProductSizeEntity> wrapper = Wrappers.lambdaQuery(ProductSizeEntity.class)
                .eq(groupId != null, ProductSizeEntity::getGroupId, groupId)
                .eq(disabledFlag != null, ProductSizeEntity::getDisabledFlag, disabledFlag)
                .and(term != null, group -> group.like(ProductSizeEntity::getCode, term)
                        .or().like(ProductSizeEntity::getName, term)
                        .or().like(ProductSizeEntity::getAliasName, term)
                        .or().like(ProductSizeEntity::getSizeSpec, term)
                        .or().like(ProductSizeEntity::getCupModel, term)
                        .or().like(ProductSizeEntity::getModel1, term)
                        .or().like(ProductSizeEntity::getModel2, term)
                        .or().like(ProductSizeEntity::getModel3, term)
                        .or().like(ProductSizeEntity::getModel4, term));
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<ProductSizeEntity, ?>>ofEntries(
                Map.entry("id", ProductSizeEntity::getId),
                Map.entry("groupId", ProductSizeEntity::getGroupId),
                Map.entry("code", ProductSizeEntity::getCode),
                Map.entry("name", ProductSizeEntity::getName),
                Map.entry("customerCode", ProductSizeEntity::getCustomerCode),
                Map.entry("customerProductName", ProductSizeEntity::getCustomerProductName),
                Map.entry("aliasName", ProductSizeEntity::getAliasName),
                Map.entry("sizeSpec", ProductSizeEntity::getSizeSpec),
                Map.entry("cupModel", ProductSizeEntity::getCupModel),
                Map.entry("model1", ProductSizeEntity::getModel1),
                Map.entry("model2", ProductSizeEntity::getModel2),
                Map.entry("model3", ProductSizeEntity::getModel3),
                Map.entry("model4", ProductSizeEntity::getModel4),
                Map.entry("sortOrder", ProductSizeEntity::getSortOrder),
                Map.entry("disabledFlag", ProductSizeEntity::getDisabledFlag),
                Map.entry("createTime", ProductSizeEntity::getCreateTime),
                Map.entry("updateTime", ProductSizeEntity::getUpdateTime)))
                .orderByAsc(ProductSizeEntity::getSortOrder)
                .orderByDesc(ProductSizeEntity::getCreateTime, ProductSizeEntity::getId);
    }
}
