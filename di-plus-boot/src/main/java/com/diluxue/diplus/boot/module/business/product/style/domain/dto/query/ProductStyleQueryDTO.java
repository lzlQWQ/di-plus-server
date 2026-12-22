package com.diluxue.diplus.boot.module.business.product.style.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.style.domain.entity.ProductStyleEntity;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 款式风格查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productStyle", value = {"id:", "name", "workMinutes", "remark", "createBy", "createTime", "updateBy", "updateTime"})
public class ProductStyleQueryDTO extends PageParam {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<ProductStyleEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // OR 查询集中在括号内，避免绕过后续的范围条件。
        LambdaQueryWrapper<ProductStyleEntity> wrapper = Wrappers.lambdaQuery(ProductStyleEntity.class)
                .and(term != null, group -> group.like(ProductStyleEntity::getName, term));
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<ProductStyleEntity, ?>>ofEntries(
                Map.entry("id", ProductStyleEntity::getId),
                Map.entry("name", ProductStyleEntity::getName),
                Map.entry("workMinutes", ProductStyleEntity::getWorkMinutes),
                Map.entry("remark", ProductStyleEntity::getRemark),
                Map.entry("createBy", ProductStyleEntity::getCreateBy),
                Map.entry("createTime", ProductStyleEntity::getCreateTime),
                Map.entry("updateBy", ProductStyleEntity::getUpdateBy),
                Map.entry("updateTime", ProductStyleEntity::getUpdateTime)))
                .orderByDesc(ProductStyleEntity::getCreateTime, ProductStyleEntity::getId);
    }
}
